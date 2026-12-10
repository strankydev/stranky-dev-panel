package dev.stranky.panel

import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import android.app.KeyguardManager
import android.os.Build
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.provider.OpenableColumns
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import com.caverock.androidsvg.SVG
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

class MainActivity: FragmentActivity() {
    private val worker=Executors.newFixedThreadPool(4)
    private lateinit var vault:Vault
    private val settings by lazy { getSharedPreferences("ui",MODE_PRIVATE) }
    private var profiles=mutableListOf<Profile>()
    private var active:Profile?=null
    private var generation=0
    private var page=0
    private var previousPage=0
    private var dir=""
    private var home=""
    private var hidden=false
    private lateinit var root:LinearLayout
    private lateinit var body:LinearLayout
    private lateinit var status:TextView
    private var dark=true
    private var visible=false
    private var aurora:Aurora?=null
    private val animated get()=settings.getBoolean("animated_background",true)
    private val timer=Handler(Looper.getMainLooper())
    private var statusData:JSONObject?=null
    private var statusFetched=0L
    private var statusBusy=false
    private var statusProblem:String?=null
    private var webmail:WebView?=null
    private var webmailDialog:android.app.Dialog?=null
    private var webmailLoading=false
    private val statusTick=object:Runnable{override fun run(){if(visible&&unlocked&&page==5){loadServiceStatus();timer.postDelayed(this,60000L)}}}
    private var logo:Bitmap?=null
    private var logoView:ImageView?=null
    private var brandView:TextView?=null
    private val cache=mutableMapOf<String,Any?>()
    private var cacheTime=0L
    private var syncEpoch=0
    private val syncErrors=mutableMapOf<String,String>()
    private var syncPending=0
    private var vaultHealthy=true
    private var unlocked=false
    private var authenticating=false
    private var authAction:(()->Unit)?=null
    private lateinit var biometricPrompt:BiometricPrompt
    private val lockEnabled get()=settings.getBoolean("biometric_lock",false)
    // Android 8–10 do not support STRONG + DEVICE_CREDENTIAL in AndroidX.
    private val authenticators get()=(if(Build.VERSION.SDK_INT>=30) BiometricManager.Authenticators.BIOMETRIC_STRONG else BiometricManager.Authenticators.BIOMETRIC_WEAK) or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private var pendingUpload:Pair<Profile,String>?=null
    private var pendingText:Pair<Profile,String>?=null
    private var imported=emptyList<Tool>()
    private val bg get()=Color.parseColor(if(dark)"#0B0D10" else "#F8F9FA")
    private val surface get()=Color.parseColor(if(dark) (if(animated)"#C918202E" else "#14181F") else (if(animated)"#EFFFFFFF" else "#FFFFFF"))
    private val border get()=Color.parseColor(if(dark)"#232933" else "#E2E8F0")
    private val fg get()=Color.parseColor(if(dark)"#F8FAFC" else "#0F172A")
    private val secondary get()=Color.parseColor(if(dark)"#94A3B8" else "#64748B")
    private val blue get()=Color.parseColor(if(dark)"#60A5FA" else "#2563EB")
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        // Screenshots and screen recording are allowed by user request.
        dark=when(settings.getString("theme","dark")){"light"->false;"system"->(resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;else->true}
        biometricPrompt=BiometricPrompt(this,ContextCompat.getMainExecutor(this),object:BiometricPrompt.AuthenticationCallback(){
            override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){
                authenticating=false
                if(isFinishing||isDestroyed)return
                val action=authAction;authAction=null
                if(!unlocked&&lockEnabled) openPanel() else action?.invoke()
            }
            override fun onAuthenticationError(errorCode:Int,errString:CharSequence){
                authenticating=false;authAction=null
                if(!isFinishing&&!isDestroyed)toast(errString.toString())
            }
            override fun onAuthenticationFailed(){ /* System prompt remains open. */ }
        })
        if(lockEnabled)drawLock() else openPanel()
        loadLogo()
    }
    private fun openPanel(){
        if(unlocked)return
        unlocked=true
        vault=Vault(this)
        try { val (p,id)=vault.load(); profiles=p.toMutableList(); active=p.find { it.id==id } ?: p.firstOrNull() } catch(e:Exception) { vaultHealthy=false; Toast.makeText(this,"Šifrované profily se nepodařilo otevřít. Původní data nebyla smazána.",Toast.LENGTH_LONG).show() }
        restoreCache(); draw(); if(active!=null) preload(); checkForUpdate()
    }

    private var updateChecked = false
    private var updateDismissed = false

    /** Kontrola nové verze při spuštění: tiše, jen když je novější verze, ukáže upozornění. */
    private fun checkForUpdate(manual: Boolean = false) {
        if (updateChecked && !manual) return
        updateChecked = true
        val current = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.6.0" } catch (_: Exception) { "1.0.6.0" }
        worker.execute {
            val release = try { UpdateCheck.latest() } catch (_: Exception) { null }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (release == null) {
                    if (manual) toast("Aktualizaci se nepodařilo zkontrolovat. Zkuste to později.")
                    return@runOnUiThread
                }
                if (!UpdateCheck.isNewer(release.version, current)) {
                    if (manual) toast("Máte nejnovější verzi $current.")
                    return@runOnUiThread
                }
                if (updateDismissed && !manual) return@runOnUiThread
                val notes = release.notes.take(500)
                AlertDialog.Builder(this).setTitle("Nová verze STRÁNKY.DEV PANEL")
                    .setMessage("Je k dispozici verze ${release.version} (nyní máte $current).\n\n$notes")
                    .setNegativeButton("Připomenout později") { _, _ -> updateDismissed = true }
                    .setNeutralButton("Zavřít", null)
                    .setPositiveButton("Stáhnout") { _, _ -> openLink(release.url) }
                    .show()
            }
        }
    }
    private fun drawLock(){
        val screen=linear().apply{gravity=Gravity.CENTER;setPadding(dp(24),dp(24),dp(24),dp(24))}
        applyBackground(screen)
        logoView=ImageView(this).apply{setImageResource(R.drawable.launcher);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="Logo STRÁNKY.DEV"}
        screen.addView(logoView,LinearLayout.LayoutParams(dp(100),dp(100)))
        brandView=text("STRÁNKY.DEV PANEL",26,fg,true).apply{gravity=Gravity.CENTER}
        screen.addView(brandView)
        logo?.let{showHeaderLogo(it)}
        val fingerprint=iconView(R.drawable.ic_fingerprint);screen.addView(fingerprint,LinearLayout.LayoutParams(dp(64),dp(64)).apply{topMargin=dp(32);bottomMargin=dp(12)})
        screen.addView(text("Aplikace je zamčená",21,fg,true).apply{gravity=Gravity.CENTER})
        screen.addView(text("Ověřte se otiskem nebo zámkem telefonu.",15,secondary).apply{gravity=Gravity.CENTER})
        addButton(screen,"Odemknout"){authenticate("Odemknout aplikaci") { openPanel() }}
        addButton(screen,"Ukončit aplikaci"){finishAndRemoveTask()}
        setContentView(screen)
    }
    private fun applyBackground(v:View){
        aurora?.stop();aurora=null
        if(animated){val a=Aurora(bg,dark);v.background=a;aurora=a;if(visible)a.start()}else v.setBackgroundColor(bg)
    }
    private fun authenticate(reason:String,action:()->Unit){
        if(authenticating)return
        val secure=getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        val availability=BiometricManager.from(this).canAuthenticate(authenticators)
        if(!secure || availability!=BiometricManager.BIOMETRIC_SUCCESS){toast("Ověření není dostupné. Nastavte v Androidu bezpečný zámek obrazovky a případně otisk prstu.");return}
        authAction=action;authenticating=true
        try{
            biometricPrompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(reason).setSubtitle("STRÁNKY.DEV PANEL").setAllowedAuthenticators(authenticators).build())
        }catch(e:Exception){authAction=null;authenticating=false;toast("Ověření se nepodařilo spustit.")}
    }
    private fun securitySettings(){
        AlertDialog.Builder(this).setTitle("Zabezpečení aplikace")
            .setMessage(if(lockEnabled)"Zámek při novém spuštění je zapnutý. Změnu potvrdíte systémovým ověřením." else "Zapněte zámek při novém spuštění aplikace. Použije se otisk nebo bezpečný zámek telefonu.")
            .setNegativeButton("Zrušit",null)
            .setPositiveButton(if(lockEnabled)"Vypnout zámek" else "Zapnout zámek"){_,_->
                val enable=!lockEnabled
                authenticate(if(enable)"Zapnout zámek" else "Vypnout zámek"){
                    if(settings.edit().putBoolean("biometric_lock",enable).commit())toast(if(enable)"Zámek zapnutý." else "Zámek vypnutý.") else toast("Nastavení se nepodařilo uložit.")
                }
            }.show()
    }
    override fun onResume(){super.onResume();visible=true;aurora?.start();webmail?.onResume();timer.removeCallbacks(statusTick);if(unlocked&&page==5)statusTick.run()}
    override fun onPause(){visible=false;aurora?.stop();webmail?.onPause();timer.removeCallbacks(statusTick);super.onPause()}
    override fun onDestroy(){wpPassword=null;timer.removeCallbacksAndMessages(null);aurora?.stop();wpWebDialog?.dismiss();webmailDialog?.dismiss();worker.shutdownNow();super.onDestroy()}
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    private fun linear(vertical:Boolean=true)=LinearLayout(this).apply { orientation=if(vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL }
    private fun shape(color:Int=surface, radius:Int=12)=GradientDrawable().apply { setColor(color);cornerRadius=dp(radius).toFloat();setStroke(dp(1),border) }
    private fun text(s:String,size:Int=15,color:Int=fg,bold:Boolean=false)=TextView(this).apply { text=s;textSize=size.toFloat();setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);setPadding(0,dp(5),0,dp(5)) }
    private fun button(s:String,on:()->Unit)=Button(this).apply { text=s;isAllCaps=false;setTextColor(blue);background=shape();setPadding(dp(10),dp(6),dp(10),dp(6));minHeight=dp(44);setOnClickListener{on()} }
    private fun addButton(parent:LinearLayout,s:String,on:()->Unit){parent.addView(button(s,on),LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(7)})}
    private fun iconView(id:Int,tint:Int=blue)=ImageView(this).apply{setImageResource(id);setColorFilter(tint);importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
    private fun decorate(b:Button,id:Int){val d=ContextCompat.getDrawable(this,id)?.mutate()?:return;d.setTint(blue);d.setBounds(0,0,dp(20),dp(20));b.setCompoundDrawablesRelative(d,null,null,null);b.compoundDrawablePadding=dp(8)}
    private fun iconButton(id:Int,label:String,on:()->Unit)=ImageButton(this).apply{setImageResource(id);setColorFilter(blue);background=shape();setPadding(dp(12),dp(12),dp(12),dp(12));contentDescription=label;setOnClickListener{on()}}
    private fun iconHeading(parent:LinearLayout,label:String,id:Int,size:Int=18){val r=row(parent);r.addView(iconView(id),LinearLayout.LayoutParams(dp(24),dp(24)).apply{marginEnd=dp(10)});r.addView(text(label,size,fg,true),LinearLayout.LayoutParams(0,-2,1f))}
    private fun toolIcon(t:Tool):Int=when(t.module){
        "Email","EmailAuth"->R.drawable.ic_mail;"Fileman"->R.drawable.ic_folder;"Quota"->R.drawable.ic_disk;"Backup"->R.drawable.ic_archive;"Ftp","VersionControl","VersionControlDeployment"->R.drawable.ic_code
        "Mysql","Postgresql"->R.drawable.ic_database;"DomainInfo","Mime","DNS","DynamicDNS"->R.drawable.ic_globe;"SSL","Tokens","DenyIp","ModSecurity"->R.drawable.ic_shield
        "ResourceUsage","StatsBar","LogManager"->R.drawable.ic_activity;"Cron"->R.drawable.ic_clock;"LangPHP","Branding"->R.drawable.ic_code;"Variables","Features"->R.drawable.ic_server;else->R.drawable.ic_grid
    }
    private fun linkButton(parent:LinearLayout,label:String,id:Int,uri:String){parent.addView(button(label){openLink(uri)}.apply{decorate(this,id)},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})}
    private fun openLink(uri:String){try{startActivity(Intent(if(uri.startsWith("mailto:"))Intent.ACTION_SENDTO else Intent.ACTION_VIEW,Uri.parse(uri)))}catch(_:android.content.ActivityNotFoundException){toast("Pro tento odkaz není dostupná aplikace.")}}
    private fun showAbout(){if(page !in 4..6)previousPage=page;page=4;draw()}
    private fun leaveAbout(){page=previousPage;draw()}
    @Suppress("DEPRECATION") override fun onBackPressed(){if(unlocked&&page in 4..6)leaveAbout() else super.onBackPressed()}
    private fun about(){
        addButton(body,"← Zpět"){leaveAbout()};title(body,"O aplikaci")
        val intro=card(body);iconHeading(intro,"STRÁNKY.DEV PANEL",R.drawable.ic_info,20)
        val version=try{packageManager.getPackageInfo(packageName,0).versionName?:"1.0.6.0"}catch(_:Exception){"1.0.6.0"}
        intro.addView(text("Verze $version • R10 • WordPress WebView",14,blue,true));intro.addView(text("Nativní Android aplikace pro vzdálenou správu hostingových účtů cPanel pomocí UAPI, API 2, Softaculous a webového WP Toolkit.",14,secondary))
        addButton(intro,"Zkontrolovat aktualizace"){checkForUpdate(manual=true)}
        val authors=card(body);iconHeading(authors,"Autoři a vývoj",R.drawable.ic_user);authors.addView(text("Michal Holcr",17,fg,true));authors.addView(text("Vývojář / vlastník • STRÁNKY.DEV",14,secondary));authors.addView(text("Vývoj s asistencí ChatGPT (OpenAI).",13,secondary));linkButton(authors,"Web STRÁNKY.DEV",R.drawable.ic_globe,"https://stranky.dev/")
        val support=card(body);supportLinks(support)
        val libraries=card(body);iconHeading(libraries,"Použité knihovny",R.drawable.ic_code)
        linkButton(libraries,"Kotlin 2.0.21",R.drawable.ic_code,"https://kotlinlang.org/")
        linkButton(libraries,"AndroidX AppCompat 1.7.0",R.drawable.ic_grid,"https://developer.android.com/jetpack/androidx/releases/appcompat")
        linkButton(libraries,"AndroidX Biometric 1.1.0",R.drawable.ic_shield,"https://developer.android.com/jetpack/androidx/releases/biometric")
        linkButton(libraries,"AndroidSVG 1.4",R.drawable.ic_code,"https://github.com/BigBadaboom/androidsvg")
        libraries.addView(text("JUnit 4.13.2 – pouze automatické testy, není součástí APK.",13,secondary));linkButton(libraries,"AndroidX – licence a zdrojové kódy",R.drawable.ic_info,"https://github.com/androidx/androidx")
        val privacy=card(body);iconHeading(privacy,"Soukromí a bezpečnost",R.drawable.ic_shield);privacy.addView(text("Snímky obrazovky jsou povolené. Nesdílejte snímky obsahující přístupové údaje nebo soukromá data hostingu. Zámek aplikace a šifrované ukládání zůstávají dostupné.",14,secondary))
    }
    private fun row(parent:LinearLayout):LinearLayout=linear(false).apply { gravity=Gravity.CENTER_VERTICAL;parent.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(5)}) }
    private fun card(parent:LinearLayout):LinearLayout=linear().apply { background=shape();setPadding(dp(14),dp(12),dp(14),dp(12));parent.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)}) }
    private fun title(parent:LinearLayout,s:String){parent.addView(text(s,23,fg,true))}
    private fun field(parent:LinearLayout,label:String,value:String="",secret:Boolean=false,multi:Boolean=false):EditText {
        parent.addView(text(label,13,secondary));return EditText(this).apply { setTextColor(fg);setHintTextColor(secondary);setText(value);isSaveEnabled=false;setSingleLine(!multi);inputType=if(secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else if(multi) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;setPadding(dp(10),dp(10),dp(10),dp(10));background=shape();if(multi)minLines=4;parent.addView(this,LinearLayout.LayoutParams(-1,-2)) }
    }
    private fun draw(){
        generation++
        webmailLoading=false
        window.statusBarColor=bg;window.navigationBarColor=bg
        window.decorView.systemUiVisibility=if(dark)0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        root=linear().apply{setPadding(dp(14),dp(10),dp(14),dp(8))};applyBackground(root)
        timer.removeCallbacks(statusTick)
        // Handle edge-to-edge on newer Android targets without covering system bars.
        root.setOnApplyWindowInsetsListener { v,insets -> v.setPadding(dp(14),dp(10)+insets.systemWindowInsetTop,dp(14),dp(8)+insets.systemWindowInsetBottom);insets.consumeSystemWindowInsets() }
        setContentView(root)
        // A dedicated full-width brand row keeps the wordmark independent of controls.
        val header=row(root).apply{gravity=Gravity.CENTER;minimumHeight=dp(106)}
        logoView=ImageView(this).apply{setImageResource(R.drawable.launcher);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="Logo STRÁNKY.DEV"}
        header.addView(logoView,LinearLayout.LayoutParams(dp(80),dp(80)))
        brandView=text("STRÁNKY.DEV\nPANEL",24,fg,true).apply{setPadding(dp(10),0,0,0)}
        header.addView(brandView,LinearLayout.LayoutParams(-2,-2))
        logo?.let{showHeaderLogo(it)}
        if(active!=null){
            val controls=row(root)
            controls.addView(button(active!!.name+"  ▾"){profilesDialog()}.apply{decorate(this,R.drawable.ic_server)},LinearLayout.LayoutParams(0,dp(48),1f))
            controls.addView(iconButton(R.drawable.ic_refresh,"Obnovit přehled"){draw();preload()},LinearLayout.LayoutParams(dp(48),dp(48)).apply{marginStart=dp(5)})
            controls.addView(iconButton(R.drawable.ic_settings,"Nastavení"){settingsDialog()},LinearLayout.LayoutParams(dp(48),dp(48)).apply{marginStart=dp(5)})
        }
        status=text(if(active==null)"1.0.6.0 · R10 · WP Engine  •  Připojení k hostingu" else "",12,secondary)
        root.addView(status)
        val scroll=ScrollView(this).apply{isFillViewport=true};body=linear();scroll.addView(body);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        if(page==4){about();return}
        if(page==5){serviceStatus();if(visible)statusTick.run();return}
        if(page==6){addButton(body,"← Zpět"){leaveAbout()};supportLinks(body);return}
        if(active==null){ if(vaultHealthy) onboarding(body) else body.addView(text("Úložiště nelze otevřít. Kvůli ochraně původních profilů je ukládání zablokováno.",15,fg));addButton(body,"O aplikaci"){showAbout()};addButton(body,"Stav služeb"){showExtra(5)};addButton(body,"Kontakt a podpora"){showExtra(6)};return }
        when(page){0->dashboard();1->emails();2->files();7->wordpress();else->tools()}
        val nav=row(root);listOf("Přehled" to R.drawable.ic_dashboard,"E-maily" to R.drawable.ic_mail,"Soubory" to R.drawable.ic_folder,"WordPress" to R.drawable.ic_wordpress,"Nástroje" to R.drawable.ic_grid).forEachIndexed{i,(label,icon)->
            val target=if(i==3)7 else if(i==4)3 else i
            val item=linear().apply{gravity=Gravity.CENTER;background=shape(if(target==page)surface else bg);minimumHeight=dp(58);isClickable=true;isFocusable=true;contentDescription=label;isSelected=target==page;setOnClickListener{page=target;draw()}}
            val tint=if(target==page)blue else secondary
            item.addView(iconView(icon,tint),LinearLayout.LayoutParams(dp(23),dp(23)))
            item.addView(text(label,10,tint,target==page).apply{gravity=Gravity.CENTER;setPadding(0,dp(3),0,0)})
            nav.addView(item,LinearLayout.LayoutParams(0,dp(60),1f).apply{marginEnd=dp(3)})
        }
    }
    private fun showHeaderLogo(bitmap:Bitmap){
        brandView?.visibility=View.GONE
        logoView?.apply{
            layoutParams=LinearLayout.LayoutParams(-1,dp(if(unlocked)104 else 150))
            setImageBitmap(bitmap);setColorFilter(fg)
        }
    }
    // Trim transparent SVG padding before scaling to the dedicated header.
    private fun trimLogo(picture:android.graphics.Picture):Bitmap {
        require(picture.width>0&&picture.height>0)
        val scale=1200f/maxOf(picture.width,picture.height)
        val w=maxOf(1,(picture.width*scale).toInt());val h=maxOf(1,(picture.height*scale).toInt())
        val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply{this.scale(w.toFloat()/picture.width,h.toFloat()/picture.height);drawPicture(picture)}
        val pixels=IntArray(w*h);bitmap.getPixels(pixels,0,w,0,0,w,h)
        var left=w;var top=h;var right=-1;var bottom=-1
        for(y in 0 until h)for(x in 0 until w)if((pixels[y*w+x] ushr 24)>12){left=minOf(left,x);top=minOf(top,y);right=maxOf(right,x);bottom=maxOf(bottom,y)}
        if(right<left||bottom<top)return bitmap
        val cropped=Bitmap.createBitmap(bitmap,left,top,right-left+1,bottom-top+1)
        if(cropped!==bitmap)bitmap.recycle()
        return cropped
    }
    private fun loadLogo(){worker.execute{
        val file=java.io.File(cacheDir,"brand-logo.png")
        if(file.exists())runCatching{android.graphics.BitmapFactory.decodeFile(file.path)?.let{bitmap->runOnUiThread{if(!isDestroyed&&logo==null){logo=bitmap;showHeaderLogo(bitmap)}}}}
        try { val c=URL("https://stranky.dev/wp-content/uploads/2026/11/default-monochrome.svg").openConnection() as HttpsURLConnection;c.connectTimeout=10000;c.readTimeout=10000;c.instanceFollowRedirects=false
            val bytes=try { check(c.responseCode==200);c.inputStream.use{Api.bounded(it,512*1024)} }finally{c.disconnect()}
            val bitmap=trimLogo(SVG.getFromInputStream(bytes.inputStream()).renderToPicture());runCatching{file.outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}};runOnUiThread{if(!isFinishing&&!isDestroyed){logo=bitmap;showHeaderLogo(bitmap)}}
        }catch(_:Exception){/* keep supplied icon and wordmark */}
    }}
    private fun errorMessage(e:Throwable):String=when(e){is javax.net.ssl.SSLException->"Chyba TLS certifikátu. Ověřte hostname a certifikát serveru.";is java.net.SocketTimeoutException->"Server neodpověděl v časovém limitu.";is java.net.UnknownHostException->"Adresa serveru nebyla nalezena.";is java.net.ConnectException->"Server není dostupný na zadaném portu.";is IllegalArgumentException,is IllegalStateException->e.message?:"Operace selhala.";else->"Operace se nezdařila (${e.javaClass.simpleName})."}
    private fun <T> task(p:Profile?=active, label:String="Načítám…", work:()->T, done:(T)->Unit, failed:(String)->Unit={toast(it)}) {
        val g=generation;status.text=label
        worker.execute{try{val data=work();runOnUiThread{if(!isDestroyed&&generation==g&&active?.id==p?.id){status.text="Připraveno";done(data)}}}catch(e:Exception){val message=errorMessage(e);runOnUiThread{if(!isDestroyed&&generation==g&&active?.id==p?.id){status.text=message;failed(message)}}}}
    }
    private fun toast(s:String){Toast.makeText(this,s,Toast.LENGTH_LONG).show()}
    private fun confirm(s:String,run:()->Unit){AlertDialog.Builder(this).setTitle("Potvrzení změny").setMessage(s).setNegativeButton("Zrušit",null).setPositiveButton("Provést"){_,_->run()}.show()}
    private fun onboarding(parent:LinearLayout,existing:Profile?=null,close:(()->Unit)?=null){
        title(parent,"Připojte svůj cPanel server");parent.addView(text("Přístup je uložen šifrovaně. Doporučujeme samostatný cPanel API token.",14,secondary))
        val name=field(parent,"Název profilu",existing?.name?:"");val host=field(parent,"Hostname / HTTPS URL",existing?.url?:"");host.hint="server.example.cz:2083"
        val user=field(parent,"Uživatelské jméno",existing?.user?:"");val token=CheckBox(this).apply{text="Použít API token (doporučeno)";setTextColor(fg);isChecked=existing?.token?:true};parent.addView(token)
        val secret=field(parent,"API token / heslo", "",true);secret.hint="Nový token nebo heslo"
        addButton(parent,"Otestovat a uložit připojení"){
            try{val url=Endpoint.normalize(host.text.toString());val u=user.text.toString().trim();val sec=secret.text.toString();require(u.matches(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]*"))&&sec.isNotBlank()){ "Vyplňte platné uživatelské jméno a token nebo heslo." };val p=Profile(existing?.id?:java.util.UUID.randomUUID().toString(),name.text.toString().ifBlank{url},url,u,sec,token.isChecked)
                task(label="Ověřuji připojení…",work={Api(p).call("Variables","get_user_information")},done={info->
                    try{val next=profiles.filterNot{it.id==p.id}+p;vault.save(next,p.id);vault.clearCache(p.id);profiles=next.toMutableList();active=p;resetProfile();cache["account"]=info;close?.invoke();page=0;draw();preload()}catch(e:Exception){toast("Profil nelze uložit: ${errorMessage(e)}")}
                })
            }catch(e:Exception){toast(errorMessage(e))}
        };parent.addView(text("Token vytvoříte v cPanelu → Security → Manage API Tokens. HTTPS je povinné; neplatné certifikáty nejsou přijímány.",13,secondary))
    }
    private fun resetProfile(){wpWebDialog?.dismiss();wpPassword=null;wpSites=null;wpProblem=null;wpAttempted=false;wpDiagnostic=null;syncEpoch++;cache.clear();cacheTime=0;syncPending=0;syncErrors.clear();suggestionCache.clear();dir="";home="";pendingUpload=null;pendingText=null}
    private fun restoreCache(){val p=active?:return;try{val j=vault.loadCache(p.id)?:return;cacheTime=j.optLong("timestamp");j.keys().forEach{k->if(k!="timestamp")cache[k]=j.opt(k).takeUnless{it==JSONObject.NULL}};updateHome(cache["account"])}catch(_:Exception){vault.clearCache(p.id)}}
    private fun persistCache(){val p=active?:return;try{vault.saveCache(p.id,cache);cacheTime=System.currentTimeMillis()}catch(_:Exception){/* RAM data remain usable */}}
    private fun updateHome(result:Any?){if(result is JSONObject){home=result.optString("homedir",result.optString("home",""));if(dir.isEmpty())dir=home}}
    private fun preload(){val p=active?:return;val epoch=++syncEpoch
        val requests=listOf(Triple("account","Variables","get_user_information"),Triple("stats","StatsBar","get_stats"),Triple("domains","DomainInfo","list_domains"),Triple("email","Email","list_pops_with_disk"),Triple("resources","ResourceUsage","get_usages"))
        syncPending=requests.size;syncErrors.clear();if(page==0)refreshDashboard()
        requests.forEach{(key,m,f)->worker.execute{
            val result=runCatching{Api(p).call(m,f,if(key=="stats")mapOf("display" to Catalog.stats) else emptyMap())}
            runOnUiThread{if(!isDestroyed&&active?.id==p.id&&syncEpoch==epoch){
                result.onSuccess{cache[key]=it;if(key=="account")updateHome(it)}.onFailure{syncErrors[key]=errorMessage(it)}
                syncPending--;if(syncPending==0&&syncErrors.size<requests.size)persistCache();if(page==0)refreshDashboard()
            }}
        }}
    }
    private fun refreshDashboard(){if(page==0&&active!=null){body.removeAllViews();dashboard(false)}}
    private fun favorites()=settings.getStringSet("favorites",Catalog.defaults)?.toSet()?:Catalog.defaults
    private fun toggle(t:Tool){val f=favorites().toMutableSet();if(!f.add(t.id))f.remove(t.id);settings.edit().putStringSet("favorites",f).apply();draw()}
    private val statLabels=linkedMapOf(
        "diskusage" to "Využití disku", "bandwidthusage" to "Přenos dat",
        "emailaccounts" to "E-mailové schránky", "sqldatabases" to "Databáze",
        "addondomains" to "Doplňkové domény", "subdomains" to "Subdomény",
        "cpanelversion" to "Verze cPanelu", "sharedip" to "Sdílená IP adresa")
    private val sectionLabels=mapOf("account" to "Informace o účtu", "stats" to "Statistiky", "domains" to "Domény", "email" to "E-maily", "resources" to "Systémové prostředky")
    private fun valueOf(j:JSONObject?,vararg keys:String):String {
        if(j==null)return ""
        for(key in keys){val v=j.opt(key);if(v!=null&&v!=JSONObject.NULL&&v !is JSONObject&&v !is JSONArray){val s=v.toString().trim();if(s.isNotEmpty()&&!s.equals("null",true))return s}}
        return ""
    }
    private fun translatedValue(v:String):String=when(v.lowercase(java.util.Locale.ROOT)){"unlimited","infinity","∞"->"Neomezeno";"true"->"Ano";"false"->"Ne";else->v}
    private fun stat(id:String):JSONObject?=jsonItems(cache["stats"]).firstOrNull{valueOf(it,"id","name").equals(id,true)}
    private fun metric(parent:LinearLayout,label:String,j:JSONObject?,bar:Boolean=true){
        val current=valueOf(j,"count","value","usage","_count")
        val unit=valueOf(j,"units")
        val limit=valueOf(j,"max","_max")
        fun withUnit(v:String):String=if(v.isNotBlank()&&unit.isNotBlank()&&v.toDoubleOrNull()!=null)"$v $unit" else v
        val maximum=if(limit=="0"&&valueOf(j,"zeroisunlimited") in listOf("1","true"))"Neomezeno" else translatedValue(limit)
        val display=if(current.isBlank())"Není k dispozici" else translatedValue(withUnit(current))+(if(maximum.isNotBlank())" / ${withUnit(maximum)}" else "")
        val line=row(parent);line.addView(text(label,14,secondary),LinearLayout.LayoutParams(0,-2,1f));line.addView(text(display,14,fg,true).apply{gravity=Gravity.END},LinearLayout.LayoutParams(0,-2,1f))
        val percent=valueOf(j,"percent").removeSuffix("%").toDoubleOrNull()
        if(bar&&current.isNotBlank()&&maximum.isNotBlank()&&maximum!="Neomezeno"&&percent!=null&&percent.isFinite()){
            parent.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=percent.toInt().coerceIn(0,100)})
            parent.addView(text("${java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag("cs-CZ")).format(percent)} %",12,secondary).apply{gravity=Gravity.END})
        }
    }
    private fun infoLine(parent:LinearLayout,label:String,value:String){
        if(value.isBlank())return
        val line=row(parent);line.addView(text(label,13,secondary),LinearLayout.LayoutParams(0,-2,1f));line.addView(text(value,14,fg,true).apply{gravity=Gravity.END},LinearLayout.LayoutParams(0,-2,1f))
    }
    private fun mainDomain():String=valueOf(cache["domains"] as? JSONObject,"main_domain").ifBlank{valueOf(cache["account"] as? JSONObject,"domain","main_domain")}
    private fun details(title:String,content:(LinearLayout)->Unit){
        val l=linear().apply{setPadding(dp(18),dp(8),dp(18),dp(16))};content(l)
        val scroll=ScrollView(this);scroll.addView(l)
        AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton("Zavřít",null).show()
    }
    private fun accountDetails(){details("Podrobnosti účtu"){l->
        val j=cache["account"] as? JSONObject
        infoLine(l,"Uživatel",active?.user.orEmpty());infoLine(l,"Hlavní doména",mainDomain());infoLine(l,"Server",active?.url.orEmpty())
        infoLine(l,"Domovský adresář",valueOf(j,"homedir","home"));infoLine(l,"Balíček hostingu",valueOf(j,"plan","package"));infoLine(l,"IP adresa",valueOf(j,"ip","sharedip").ifBlank{valueOf(stat("sharedip"),"value","count")});infoLine(l,"Verze cPanelu",valueOf(stat("cpanelversion"),"value","count"))
        val d=cache["domains"] as? JSONObject
        if(d!=null){for((key,label) in listOf("addon_domains" to "Doplňkové domény","sub_domains" to "Subdomény","parked_domains" to "Aliasy")){
            val arr=d.optJSONArray(key)?:continue;l.addView(text(label,15,fg,true));if(arr.length()==0)l.addView(text("Žádné",13,secondary));for(i in 0 until minOf(arr.length(),150))l.addView(text(arr.optString(i),14,fg));if(arr.length()>150)l.addView(text("Zobrazeno prvních 150 položek.",12,secondary))
        }}
        addButton(l,"Technický výpis účtu"){resultDialog("Technický výpis účtu",cache["account"])}
        addButton(l,"Technický výpis domén"){resultDialog("Technický výpis domén",cache["domains"])}
    }}
    private fun usageDetails(){details("Podrobnosti využití"){l->
        for((id,label) in statLabels){if(id!="cpanelversion"&&id!="sharedip")metric(l,label,stat(id))}
        l.addView(text("Systémové prostředky",17,fg,true))
        if(cache["resources"]==null)l.addView(text("Údaje o CPU a paměti nejsou k dispozici.",13,secondary)) else addButton(l,"Zobrazit CPU, RAM a další limity"){resultDialog("Systémové prostředky",cache["resources"])}
        addButton(l,"Technický výpis statistik"){resultDialog("Technický výpis statistik",cache["stats"])}
    }}
    private fun dashboard(load:Boolean=true){
        title(body,"Přehled")
        body.addView(text(if(syncPending>0)"Aktualizuji údaje…" else if(cacheTime>0)"Poslední uložený přehled: "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT,java.util.Locale.forLanguageTag("cs-CZ")).format(java.util.Date(cacheTime)) else "Přehled zatím nebyl načten.",12,secondary))
        if(syncErrors.isNotEmpty()){
            body.addView(text("Některé údaje se nepodařilo aktualizovat.",13,secondary))
            addButton(body,"Podrobnosti synchronizace"){details("Synchronizace"){l->syncErrors.forEach{(key,error)->l.addView(text("${sectionLabels[key]?:key}: $error",14,fg))}}}
        }
        val info=card(body);iconHeading(info,"Hostingový účet",R.drawable.ic_user);infoLine(info,"Uživatel",active?.user.orEmpty());infoLine(info,"Hlavní doména",mainDomain().ifBlank{"Není k dispozici"});addButton(info,"Podrobnosti"){accountDetails()}
        val usage=card(body);iconHeading(usage,"Využití hostingu",R.drawable.ic_activity);metric(usage,"Disk",stat("diskusage"));metric(usage,"E-maily",stat("emailaccounts"),false);metric(usage,"Databáze",stat("sqldatabases"),false);addButton(usage,"Podrobnosti"){usageDetails()}
        val quick=row(body);quick.addView(button("Stav služeb"){showExtra(5)}.apply{decorate(this,R.drawable.ic_activity)},LinearLayout.LayoutParams(0,-2,1f));quick.addView(button("Podpora"){showExtra(6)}.apply{decorate(this,R.drawable.ic_mail)},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(6)})
        addButton(body,"WordPress · WP Engine"){page=7;draw()}
        body.addView(text("Oblíbené nástroje",16,secondary,true))
        val selected=(Catalog.tools+imported).filter{it.id in favorites()}.distinctBy{it.id};selected.chunked(2).forEach{pair->val r=row(body);pair.forEach{t->val c=linear().apply{background=shape();setPadding(dp(12),dp(12),dp(12),dp(12))};r.addView(c,LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(5)});c.addView(iconView(toolIcon(t)),LinearLayout.LayoutParams(dp(28),dp(28)));c.addView(text(t.title,15,fg,true));c.minimumHeight=dp(90);c.isFocusable=true;c.contentDescription=t.title;c.setOnClickListener{openTool(t)};c.setOnLongClickListener{toggle(t);true}}}
    }
    private fun jsonItems(data:Any?,key:String=""):List<JSONObject>{val a=when(data){is JSONArray->data;is JSONObject->data.optJSONArray(key)?:data.optJSONArray("files")?:JSONArray().put(data);else->JSONArray()};return (0 until a.length()).mapNotNull{a.optJSONObject(it)}}
    private fun renderData(parent:LinearLayout,value:Any?,stats:Boolean=false){
        when(value){null,JSONObject.NULL->parent.addView(text("Bez dat / operace dokončena.",13,secondary));is JSONArray->{if(value.length()==0)parent.addView(text("Žádné položky.",13,secondary));for(i in 0 until minOf(value.length(),150)){val item=value.opt(i);val c=if(item is JSONObject)card(parent) else parent;renderData(c,item,stats)};if(value.length()>150)parent.addView(text("Zobrazeno prvních 150 položek.",13,secondary))};is JSONObject->{if(stats){val label=value.optString("item",value.optString("name",""));val usage=value.optString("value",value.optString("usage",""));if(label.isNotBlank())parent.addView(text("$label   $usage",15,fg,true));val percent=value.optString("percent").removeSuffix("%").toDoubleOrNull();if(percent!=null){parent.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=percent.toInt().coerceIn(0,100)})}}
            value.keys().forEach{k->if(!Regex("(?i)password|passwd|secret|token|private.?key|authorization").containsMatchIn(k)){val v=value.opt(k);parent.addView(text("$k: ${if(v is JSONObject||v is JSONArray)v.toString() else v}",13,secondary))}}};else->parent.addView(text(value.toString(),14,fg))}
    }
    private fun watch(e:EditText,run:(String)->Unit){e.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){run(s.toString())};override fun afterTextChanged(s:Editable?){} })}
    private fun mailboxAddress(j:JSONObject):String {
        val address=valueOf(j,"email","login");val domain=valueOf(j,"domain")
        return if(address.contains('@')||domain.isBlank())address else "$address@$domain"
    }
    // WordPress section (page 7). The optional password is kept in RAM only.
    private var wpPassword:Pair<String,String>?=null
    private var wpSites:List<WpSite>?=null
    private var wpProblem:String?=null
    private var wpDiagnostic:String?=null
    private var wpAttempted=false
    private var wpBusy=false
    private fun wpApi(p:Profile):Softaculous {
        val password=wpPassword?.takeIf{it.first==p.id}?.second
        return Softaculous(if(password!=null)p.copy(secret=password,token=false) else p)
    }
    private fun wpRefreshView(){if(page==7&&unlocked&&!isDestroyed){body.removeAllViews();wordpress()}}
    private fun <T> wpRun(label:String,work:(Softaculous)->T,success:(T)->Unit,mutation:Boolean=false){
        val p=active?:return
        if(wpBusy){toast("Jiná operace WordPress právě probíhá.");return}
        val client=wpApi(p);wpBusy=true;wpProblem=null;status.text=label;wpRefreshView()
        worker.execute{
            val result=runCatching{work(client)}
            runOnUiThread{
                wpBusy=false
                if(isDestroyed)return@runOnUiThread
                if(active?.id!=p.id){if(mutation)toast(if(result.isSuccess)"Operace na ${p.name} dokončena." else "Výsledek operace na ${p.name} ověřte ve správci.");wpRefreshView();return@runOnUiThread}
                result.onSuccess{status.text="Připraveno";success(it)}.onFailure{e->
                    val msg=errorMessage(e)+(if(mutation)" Ověřte stav ve správci před opakováním." else "")
                    wpProblem=msg;status.text=msg;toast(msg)
                }
                wpRefreshView()
            }
        }
    }
    private fun wpLoad(){if(wpBusy)return;wpAttempted=true;wpRun("Načítám WordPress…",{it.list()},{wpSites=it})}
    private fun wpChange(label:String,work:(Softaculous)->Unit){wpRun(label,work,{toast("Softaculous potvrdil dokončení.");wpLoad()},true)}
    private fun wpPasswordDialog(){
        val p=active?:return;val l=linear().apply{setPadding(dp(16),dp(10),dp(16),dp(12))}
        l.addView(text("Některé instalace Softaculous nepřijímají API token. Heslo se použije pouze v této relaci, nebude uloženo do profilu.",14,secondary))
        val input=field(l,"Heslo cPanel účtu",secret=true)
        AlertDialog.Builder(this).setTitle("Přihlášení Softaculous").setView(l).setNegativeButton("Zrušit",null).setNeutralButton("Použít profil"){_,_->if(active?.id==p.id&&!wpBusy){wpPassword=null;wpSites=null;wpLoad()}}.setPositiveButton("Přihlásit"){_,_->if(active?.id==p.id&&!wpBusy){val s=input.text.toString();if(s.isNotBlank()){wpPassword=p.id to s;wpSites=null;wpLoad()}else toast("Zadejte heslo.")}}.show()
    }
    private var wpWebDialog:android.app.Dialog?=null
    private var wpWebCleaning=false
    private fun openWpWeb(target:String){
        val p=active?:return
        if(wpWebDialog!=null||wpWebCleaning||webmailDialog!=null||webmailLoading)return
        val route=WpSessionRoute(p.url)
        val options=arrayOf("Přihlásit v cPanelu", "Jednorázový SSO odkaz (WHM)")
        AlertDialog.Builder(this).setTitle("WordPress · webová relace").setItems(options){_,i->
            if(active?.id!=p.id)return@setItems
            if(i==0)showWpWeb(p,target,null) else {
                val l=linear().apply{setPadding(dp(16),dp(8),dp(16),dp(8))}
                val input=field(l,"Jednorázová HTTPS URL pro tento cPanel",secret=true)
                AlertDialog.Builder(this).setTitle("SSO cPanel").setView(l).setNegativeButton("Zrušit",null).setPositiveButton("Otevřít"){_,_->
                    val url=input.text.toString().trim();input.text.clear()
                    if(active?.id==p.id){if(route.sso(url))showWpWeb(p,target,url) else toast("Neplatný SSO odkaz pro tento server.")}
                }.show()
            }
        }.setNegativeButton("Zrušit",null).show()
    }
    private fun showWpWeb(p:Profile,target:String,sso:String?){
        if(wpWebDialog!=null||wpWebCleaning||webmailDialog!=null||webmailLoading||isDestroyed||isFinishing||active?.id!=p.id)return
        val route=WpSessionRoute(p.url)
        val dialog=android.app.Dialog(this,android.R.style.Theme_Material_Light_NoActionBar)
        wpWebDialog=dialog
        val container=linear();val bar=row(container)
        val view=WebView(this);val feedback=text("Připojuji k cPanelu…",13,secondary)
        val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100}
        var disposed=false;var rendererGone=false;var ready=false;var pending=target!="home";var sessionHome:String?=null;var pageFailed=false
        bar.addView(button("Zavřít"){dialog.dismiss()},LinearLayout.LayoutParams(0,-2,1f))
        bar.addView(button("cPanel"){if(ready){pending=false;view.loadUrl(sessionHome?:route.origin+"/")}},LinearLayout.LayoutParams(0,-2,1f))
        bar.addView(button("Správce"){if(ready){val url=view.url?.let{route.destination(it,target)}?:sessionHome?.let{route.destination(it,target)};if(url!=null){pending=false;view.loadUrl(url)}else toast("Nejdříve dokončete přihlášení.")}},LinearLayout.LayoutParams(0,-2,1f))
        bar.addView(button("Obnovit"){if(ready)view.reload()},LinearLayout.LayoutParams(0,-2,1f))
        container.addView(progress,LinearLayout.LayoutParams(-1,dp(4)));container.addView(feedback);container.addView(view,LinearLayout.LayoutParams(-1,0,1f))
        container.setBackgroundColor(Color.WHITE);feedback.setTextColor(Color.DKGRAY);view.setBackgroundColor(Color.WHITE)
        view.settings.apply{javaScriptEnabled=true;domStorageEnabled=true;useWideViewPort=true;loadWithOverviewMode=true;builtInZoomControls=true;displayZoomControls=false;allowFileAccess=false;allowContentAccess=false;mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW;javaScriptCanOpenWindowsAutomatically=false;setSupportMultipleWindows(false);cacheMode=WebSettings.LOAD_NO_CACHE;saveFormData=false; if(Build.VERSION.SDK_INT>=33)setAlgorithmicDarkeningAllowed(false)}
        val cookies=CookieManager.getInstance();cookies.setAcceptCookie(true);cookies.setAcceptThirdPartyCookies(view,false)
        WebView.setWebContentsDebuggingEnabled(false)
        val timeout=Runnable{if(!disposed)feedback.text="Načítání trvá déle. Zkuste Obnovit nebo cPanel."}
        view.webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest):Boolean{if(!route.allows(r.url.toString())){if(r.isForMainFrame)feedback.text="Přechod mimo server cPanel byl zablokován.";return true};return false}
            override fun shouldInterceptRequest(v:WebView,r:WebResourceRequest):WebResourceResponse?=if(route.allows(r.url.toString()))null else WebResourceResponse("text/plain","UTF-8",java.io.ByteArrayInputStream(byteArrayOf()))
            override fun onPageStarted(v:WebView,url:String,favicon:Bitmap?){if(!route.allows(url)){v.stopLoading();return};pageFailed=false;feedback.text="Načítám cPanel…";timer.removeCallbacks(timeout);timer.postDelayed(timeout,45000)}
            override fun onPageFinished(v:WebView,url:String){
                if(disposed||pageFailed||!route.allows(url)||v.url!=url)return
                timer.removeCallbacks(timeout)
                val next=route.destination(url,target)
                if(next!=null){val token=route.token(url);sessionHome=route.origin+token+"/frontend/"+java.net.URI(url).path.removePrefix("$token/frontend/").substringBefore('/')+"/index.html";if(pending){pending=false;if(url!=next){v.loadUrl(next);return}}}
                if(route.token(url)==null){feedback.text="Přihlaste se do cPanelu (včetně případného 2FA)."}else feedback.text="Webová relace cPanelu · ${if(target=="toolkit")"WP Toolkit" else if(target=="softaculous")"WordPress Manager" else "cPanel"}"
            }
            override fun onReceivedError(v:WebView,r:WebResourceRequest,e:android.webkit.WebResourceError){if(r.isForMainFrame){pageFailed=true;timer.removeCallbacks(timeout);feedback.text="Chyba načítání (${e.errorCode}). Zkuste cPanel nebo Obnovit."}}
            override fun onReceivedHttpError(v:WebView,r:WebResourceRequest,e:WebResourceResponse){if(r.isForMainFrame){pageFailed=true;timer.removeCallbacks(timeout);feedback.text="HTTP ${e.statusCode}. Zkuste cPanel a otevřete správce ručně."}}
            override fun onReceivedSslError(v:WebView,h:android.webkit.SslErrorHandler,e:android.net.http.SslError){h.cancel();pageFailed=true;timer.removeCallbacks(timeout);feedback.text="Neplatný HTTPS certifikát. Připojení zastaveno."}
            override fun onRenderProcessGone(v:WebView,d:android.webkit.RenderProcessGoneDetail):Boolean{rendererGone=true;dialog.dismiss();toast("WebView se ukončil. Otevřete správce znovu.");return true}
        }
        view.webChromeClient=object:WebChromeClient(){override fun onProgressChanged(v:WebView,n:Int){progress.progress=n;progress.visibility=if(n==100)View.GONE else View.VISIBLE}}
        dialog.setContentView(container)
        dialog.setOnDismissListener{disposed=true;timer.removeCallbacks(timeout);if(!rendererGone){view.stopLoading();view.clearHistory();view.clearCache(true)};container.removeView(view);view.destroy();wpWebDialog=null;wpWebCleaning=true;android.webkit.WebStorage.getInstance().deleteAllData();cookies.removeAllCookies{cookies.flush();wpWebCleaning=false}}
        dialog.show();dialog.window?.setLayout(-1,-1);dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        cookies.removeAllCookies{if(!disposed&&active?.id==p.id){cookies.flush();ready=true;view.loadUrl(sso?:route.origin+"/")}}
    }

    private fun wordpress(){
        val p=active?:return
        title(body,"WordPress")
        body.addView(text("WP Engine · WP Toolkit / Softaculous",14,blue,true))
        val toolkit=card(body);iconHeading(toolkit,"WP Toolkit · cPanel",R.drawable.ic_wordpress)
        toolkit.addView(text("Webový správce se otevírá v aplikaci. Přihlaste se do cPanelu nebo použijte jednorázový WHM SSO odkaz.",14,secondary))
        addButton(toolkit,"Otevřít WP Toolkit"){openWpWeb("toolkit")}
        addButton(toolkit,"Otevřít cPanel (náhradní přístup)"){openWpWeb("home")}
        addButton(toolkit,"WordPress Admin · zadat adresu"){wpManualAdmin()}
        addButton(toolkit,"Diagnostika dostupnosti"){wpDiagnose()}
        wpDiagnostic?.let{toolkit.addView(text(it,14,secondary))}
        val actions=card(body);iconHeading(actions,"Softaculous · instalace a správa",R.drawable.ic_wordpress)
        val buttons=row(actions)
        buttons.addView(button("+ Instalovat"){if(!wpBusy)wpInstall(false) else toast("Probíhá operace.")},LinearLayout.LayoutParams(0,-2,1f))
        buttons.addView(button("Importovat"){if(!wpBusy)wpInstall(true) else toast("Probíhá operace.")},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(6)})
        addButton(actions,"Otevřít Softaculous WordPress Manager (web)"){openWpWeb("softaculous")}
        addButton(actions,"Přihlášení Softaculous / použít heslo"){if(!wpBusy)wpPasswordDialog() else toast("Probíhá operace.")}
        val heading=row(body);heading.addView(text("Instalace Softaculous",19,fg,true),LinearLayout.LayoutParams(0,-2,1f));heading.addView(iconButton(R.drawable.ic_refresh,"Obnovit instalace"){wpLoad()},LinearLayout.LayoutParams(dp(44),dp(44)))
        if(wpBusy)body.addView(text("Probíhá komunikace se Softaculous…",13,secondary))
        wpProblem?.let{body.addView(text(it,14,fg))}
        val sites=wpSites
        if(sites!=null){
            body.addView(text("${sites.size} instalací"+(if(wpProblem!=null)" · poslední načtené údaje" else ""),13,secondary))
            if(sites.isEmpty())body.addView(text("V Softaculous nejsou evidovány žádné instalace WordPress. Existující web lze importovat.",14,secondary))
            for(site in sites){
                val c=card(body);iconHeading(c,site.name,R.drawable.ic_wordpress,17)
                c.addView(text(site.url,14,secondary));c.addView(text("WordPress ${site.version.ifBlank{"verze neuvedena"}}",13,secondary))
                val r=row(c);r.addView(button("Otevřít web"){openLink(site.url)},LinearLayout.LayoutParams(0,-2,1f));r.addView(button("WP Admin"){if(!wpBusy)wpAdmin(site)},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(6)})
                addButton(c,"Spravovat / podrobnosti"){if(!wpBusy)wpManage(site) else toast("Probíhá operace.")}
            }
        }else if(!wpBusy&&wpProblem==null)body.addView(text("Seznam zatím nebyl načten.",14,secondary))
        if(!wpAttempted&&!wpBusy)addButton(body,"Načíst instalace Softaculous"){wpLoad()}
    }
    private fun wpManualAdmin(){
        val p=active?:return;val l=linear().apply{setPadding(dp(16),dp(8),dp(16),dp(12))}
        val input=field(l,"HTTPS adresa WordPress webu",mainDomain().takeIf{it.isNotBlank()}?.let{"https://$it"}.orEmpty())
        val dialog=AlertDialog.Builder(this).setTitle("WordPress Admin").setView(l).setNegativeButton("Zrušit",null).setPositiveButton("Otevřít",null).create()
        dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            if(active?.id!=p.id){dialog.dismiss();return@setOnClickListener}
            runCatching{WpBrowser.admin(input.text.toString())}.onSuccess{dialog.dismiss();openLink(it)}.onFailure{toast("Zadejte platnou HTTPS adresu webu bez parametrů.")}
        }
    }
    private fun wpDiagnose(){
        val p=active?:return
        if(wpBusy){toast("Probíhá operace.");return}
        val epoch=syncEpoch
        wpBusy=true;wpDiagnostic="Ověřuji cPanel Features…";wpRefreshView()
        worker.execute{
            val result=runCatching{Api(p).call("Features","list_features")}
            val message=result.fold({data->
                val summary=WpFeatureReport.describe(data)
                "cPanel UAPI odpovědělo. $summary Ověřte skutečný přístup otevřením WP Toolkit v aplikaci."
            },{e->"Diagnostika cPanel UAPI: "+errorMessage(e)})
            runOnUiThread{
                wpBusy=false
                if(isDestroyed)return@runOnUiThread
                if(active?.id==p.id&&syncEpoch==epoch){wpDiagnostic=message}
                wpRefreshView()
            }
        }
    }
    private fun wpInstall(importing:Boolean){
        val p=active?:return;val l=linear().apply{setPadding(dp(16),dp(8),dp(16),dp(12))}
        l.addView(text(if(importing)"Přidá existující instalaci do evidence Softaculous." else "Instalace přes HTTPS. Softaculous zkontroluje existující soubory; přepisování není povoleno.",14,secondary))
        val domain=field(l,"Doména (bez https://)",mainDomain())
        val dir=field(l,"Adresář (prázdný = kořen)",if(importing)"" else "wp")
        val name=if(!importing)field(l,"Název webu","Můj WordPress")else null
        val db=if(!importing)field(l,"Název nové databáze","wp_"+java.util.UUID.randomUUID().toString().take(6))else null
        val user=if(!importing)field(l,"Uživatelské jméno správce","")else null
        val password=if(!importing)field(l,"Heslo správce (min. 12 znaků)",secret=true)else null
        val email=if(!importing)field(l,"E-mail správce")else null
        val lang=if(!importing)field(l,"Jazyk WordPress (cs nebo en)","cs")else null
        val scroll=ScrollView(this);scroll.addView(l)
        val dialog=AlertDialog.Builder(this).setTitle(if(importing)"Import WordPress" else "Nová instalace WordPress").setView(scroll).setNegativeButton("Zrušit",null).setPositiveButton(if(importing)"Importovat" else "Instalovat",null).create()
        dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            if(active?.id!=p.id||wpBusy){toast("Profil se změnil nebo probíhá jiná operace.");return@setOnClickListener}
            val d=domain.text.toString().trim();val path=dir.text.toString().trim().trim('/');val n=name?.text?.toString()?.trim().orEmpty();val database=db?.text?.toString()?.trim().orEmpty();val u=user?.text?.toString()?.trim().orEmpty();val pw=password?.text?.toString().orEmpty();val em=email?.text?.toString()?.trim().orEmpty();val language=lang?.text?.toString()?.trim().orEmpty()
            try{WpRules.target(d,path);if(!importing)require(database.matches(Regex("[A-Za-z0-9_]{1,32}"))&&u.isNotBlank()&&pw.length>=12&&em.contains('@')&&n.isNotBlank()&&language.matches(Regex("[a-z]{2}(?:_[A-Z]{2})?"))){"Zkontrolujte všechny údaje a délku hesla."}}catch(e:IllegalArgumentException){toast(e.message.orEmpty());return@setOnClickListener}
            confirm("${if(importing)"Importovat" else "Instalovat"} WordPress na https://$d${if(path.isBlank())"/" else "/$path"} v profilu ${p.name}?"){
                if(active?.id!=p.id||wpBusy){toast("Profil se změnil nebo probíhá jiná operace.");return@confirm}
                dialog.dismiss();wpChange(if(importing)"Importuji WordPress…" else "Instaluji WordPress…"){api->if(importing)api.importSite(d,path)else api.install(d,path,database,u,pw,em,n,language)}
            }
        }
    }
    private fun wpAdmin(site:WpSite){
        val p=active?:return
        AlertDialog.Builder(this).setTitle("WordPress administrace").setMessage(site.url).setNegativeButton("Zrušit",null).setNeutralButton("Ruční přihlášení"){_,_->if(active?.id==p.id){val uri=java.net.URI(site.url);val clean=java.net.URI("https",null,uri.host,if(uri.scheme=="https")uri.port else -1,uri.path.orEmpty().trimEnd('/')+"/wp-admin/",null,null).toASCIIString();openLink(clean)}}.setPositiveButton("Přihlásit přes SSO"){_,_->if(active?.id==p.id)wpRun("Vytvářím WordPress SSO…",{it.signOn(site)},{url->if(page==7)openLink(url)})}.show()
    }
    private fun wpManage(site:WpSite){
        val p=active?:return
        val choices=arrayOf("Vytvořit zálohu souborů a databáze","Aktualizovat WordPress","Nastavit automatické aktualizace jádra","Automatické aktualizace pluginů","Automatické aktualizace šablon","WP_DEBUG – zapnout / vypnout","Pluginy","Šablony","Vytvořit staging","Klonovat web","Pokročilá správa v Softaculous")
        fun operation(label:String,work:(Softaculous)->Unit){confirm("$label\n${site.url}\nProfil: ${p.name}"){if(active?.id==p.id&&!wpBusy)wpChange("Provádím operaci WordPress…",work)else toast("Profil se změnil nebo probíhá operace.")}}
        fun setting(label:String,key:String,options:Array<String>){AlertDialog.Builder(this).setTitle(label).setItems(options){_,i->operation("$label: ${options[i]}"){it.setting(site,key,i.toString())}}.setNegativeButton("Zrušit",null).show()}
        AlertDialog.Builder(this).setTitle(site.name).setItems(choices){_,i->when(i){
            0->operation("Vytvořit zálohu?"){it.backup(site)}
            1->operation("Aktualizovat WordPress? Před aktualizací doporučujeme zálohu."){it.upgrade(site)}
            2->setting("Automatické aktualizace jádra","auto_upgrade_core",arrayOf("Vypnout","Pouze malé aktualizace","Všechny aktualizace"))
            3->setting("Automatické aktualizace pluginů","auto_upgrade_plugins",arrayOf("Vypnout","Zapnout"))
            4->setting("Automatické aktualizace šablon","auto_upgrade_themes",arrayOf("Vypnout","Zapnout"))
            5->setting("WP_DEBUG (na produkci doporučeno vypnout)","wp_debug",arrayOf("Vypnout","Zapnout"))
            6->wpExtensions(site,"plugins")
            7->wpExtensions(site,"themes")
            8->wpCopy(site,true)
            9->wpCopy(site,false)
            10->if(active?.id==p.id)openWpWeb("softaculous")
        }}.setNegativeButton("Zavřít",null).show()
    }

    private fun wpCopy(site:WpSite,staging:Boolean){
        val p=active?:return;val l=linear().apply{setPadding(dp(16),dp(8),dp(16),dp(12))}
        val domain=field(l,"Cílová doména",java.net.URI(site.url).host);val dir=field(l,"Nový adresář",if(staging)"staging" else "copy");val db=field(l,"Nová databáze","wp_"+java.util.UUID.randomUUID().toString().take(6))
        l.addView(text("Zdroj: ${site.url}. Cíl musí být samostatná instalace. Nasazení stagingu na produkci zůstává ve webovém správci.",13,secondary))
        AlertDialog.Builder(this).setTitle(if(staging)"Vytvořit staging" else "Klonovat WordPress").setView(l).setNegativeButton("Zrušit",null).setPositiveButton("Pokračovat"){_,_->
            val d=domain.text.toString().trim();val path=dir.text.toString().trim().trim('/');val database=db.text.toString().trim()
            try{WpRules.target(d,path);require(path.isNotBlank()&&database.matches(Regex("[A-Za-z0-9_]{1,32}"))&&!WpRules.sameTarget(site.url,d,path)){"Zvolte nový adresář a novou databázi, odlišný od původní instalace."}}catch(e:IllegalArgumentException){toast(e.message.orEmpty());return@setPositiveButton}
            confirm("${if(staging)"Vytvořit staging" else "Klonovat"} ${site.url} do $d/$path v profilu ${p.name}?"){if(active?.id==p.id&&!wpBusy)wpChange("Vytvářím kopii webu…"){it.copySite(site,d,path,database,staging)}}
        }.show()
    }
    private fun wpExtensions(site:WpSite,type:String){
        val p=active?:return;val label=if(type=="plugins")"Pluginy" else "Šablony"
        wpRun("Načítám $label…",{it.extensions(site,type)},{items->
            if(page==7&&active?.id==p.id){details(label+" · "+site.name){l->
                l.addView(text("Po každé změně zavřete tento seznam a otevřete jej znovu pro aktuální stav.",12,secondary))
                addButton(l,"+ Instalovat z WordPress.org"){wpExtensionInstall(site,type)}
                if(items.isEmpty())l.addView(text("Žádná rozšíření.",14,secondary))
                for(item in items){val c=card(l);c.addView(text(item.name,16,fg,true));c.addView(text(item.path+" · "+item.version.ifBlank{"verze neuvedena"},12,secondary));c.addView(text(when(item.active){true->"Aktivní";false->"Neaktivní";null->"Stav neuveden"},13,secondary))
                    if(item.active!=true)addButton(c,"Aktivovat"){confirm("Aktivovat ${item.name} na ${site.url}?"){if(active?.id==p.id&&!wpBusy)wpChange("Aktivuji rozšíření…"){it.extensionAction(site,type,item.path,"activate")}}}
                    if(type=="plugins"&&item.active!=false)addButton(c,"Deaktivovat"){confirm("Deaktivovat ${item.name} na ${site.url}?"){if(active?.id==p.id&&!wpBusy)wpChange("Deaktivuji plugin…"){it.extensionAction(site,type,item.path,"deactivate")}}}
                }
            }}
        })
    }
    private fun wpExtensionInstall(site:WpSite,type:String){
        val p=active?:return;val l=linear().apply{setPadding(dp(16),dp(8),dp(16),dp(12))};val slug=field(l,"Identifikátor z WordPress.org (slug)")
        AlertDialog.Builder(this).setTitle(if(type=="plugins")"Instalovat plugin" else "Instalovat šablonu").setView(l).setNegativeButton("Zrušit",null).setPositiveButton("Pokračovat"){_,_->val s=slug.text.toString().trim();if(!WpRules.slug(s)){toast("Neplatný identifikátor.");return@setPositiveButton};confirm("Instalovat $s na ${site.url}?"){if(active?.id==p.id&&!wpBusy)wpChange("Instaluji rozšíření…"){it.extensionAction(site,type,s,"install")}}}.show()
    }

    private fun emails(){
        val p=active?:return;title(body,"E-mailové schránky")
        val list=linear();body.addView(list)
        val search=field(body,"Vyhledat schránku")
        val manage=card(body);iconHeading(manage,"Správa e-mailů",R.drawable.ic_settings)
        addButton(manage,"+ Vytvořit e-mailovou schránku"){emailForm(null,"add_pop")}
        addButton(manage,"Spravovat existující schránky"){
            val items=jsonItems(cache["email"]).map{mailboxAddress(it)}.filter{it.contains('@')}
            if(items.isEmpty())toast("Nejsou načtené žádné schránky.") else AlertDialog.Builder(this).setTitle("Vyberte schránku").setItems(items.toTypedArray()){_,i->emailActions(items[i])}.setNegativeButton("Zrušit",null).show()
        }
        addButton(manage,"Obnovit seznam"){draw()}
        fun show(query:String){
            list.removeAllViews();val items=jsonItems(cache["email"]).map{mailboxAddress(it)}.filter{it.contains('@')}.distinct().sorted()
            val filtered=items.filter{it.contains(query,true)};list.addView(text("${filtered.size} schránek",13,secondary))
            if(filtered.isEmpty())list.addView(text("Žádné odpovídající schránky.",14,secondary))
            filtered.forEach{addr->val c=card(list);val r=row(c);r.addView(iconView(R.drawable.ic_mail),LinearLayout.LayoutParams(dp(22),dp(22)).apply{marginEnd=dp(8)});r.addView(text(addr,14,fg,true),LinearLayout.LayoutParams(0,-2,1f));r.addView(button("Zobrazit e-maily"){openMailbox(p,addr)}.apply{textSize=12f},LinearLayout.LayoutParams(-2,-2))}
        }
        watch(search){show(it)};if(cache.containsKey("email"))show("")
        task(work={Api(p).call("Email","list_pops_with_disk")},done={cache["email"]=it;persistCache();show(search.text.toString())},failed={list.addView(text(it,14,secondary))})
    }
    private fun openMailbox(p:Profile,address:String,direct:Boolean=true){
        if(webmailLoading||webmailDialog!=null||wpWebDialog!=null||wpWebCleaning)return
        webmailLoading=true
        task(p,label="Otevírám webmail…",work={WebmailSession.create(p,address,direct)},done={session->
            webmailLoading=false;showWebmail(p,address,session)
        },failed={
            webmailLoading=false
            AlertDialog.Builder(this).setTitle("Webmail – chyba vytvoření relace")
                .setMessage("UAPI Session/create_webmail_session_for_mail_user: $it")
                .setNegativeButton("Zrušit",null)
                .setPositiveButton("Ruční přihlášení"){_,_->showWebmail(p,address,null)}.show()
        })
    }
    private fun showWebmail(p:Profile,address:String,session:WebmailSession?,manualProxy:Boolean=false){
        if(webmailDialog!=null||isFinishing||isDestroyed)return
        val directOrigin=session?.directOrigin ?: WebmailSession.profileOrigin(p)
        val origin=session?.origin ?: if(manualProxy) WebmailSession.WEBMAIL_URL else directOrigin
        fun allowed(uri:Uri)=runCatching{WebmailSession.allows(java.net.URI(uri.toString()),directOrigin)}.getOrDefault(false)
        // Non-floating dialog: its own full-size window, no panel padding or dimmed card.
        val dialog=android.app.Dialog(this,android.R.style.Theme_Material_Light_NoActionBar)
        webmailDialog=dialog
        val container=linear().apply{setBackgroundColor(bg)}
        val controls=linear(false).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(dp(6),0,dp(6),0)}
        container.addView(controls,LinearLayout.LayoutParams(-1,-2))
        val view=WebView(this);webmail=view
        var afterClose:(()->Unit)?=null
        fun reopen(action:()->Unit){afterClose=action;dialog.dismiss()}
        var disposed=false;var failed=false;var loading=true;var redirected=false
        var navigation=0;var lastProgress=-1;var blocked=0;var rendererGone=false
        val start=android.os.SystemClock.elapsedRealtime()
        val trace=mutableListOf<String>()
        fun note(message:String){if(!disposed){if(trace.size>=100)trace.removeAt(0);trace.add("${(android.os.SystemClock.elapsedRealtime()-start)/1000}s  $message")}}
        // Deliberately omit URL path parameters, session tokens, cookies, mailbox and message content.
        fun safeLocation(uri:Uri):String=WebmailSession.safeLocation(uri.toString())
        note(if(session!=null)"UAPI: relace vytvořena; režim ${if(origin==directOrigin)"přímý 2096" else "proxy 443"}" else "Ruční přihlášení")
        note("Cíl: ${safeLocation(Uri.parse(origin))}")
        note("Android ${Build.VERSION.SDK_INT}; WebView ${runCatching{WebView.getCurrentWebViewPackage()?.versionName}.getOrNull() ?: "neznámý"}")
        val feedback=text("Připojuji k webmailu…",13,secondary).apply{setPadding(dp(8),dp(4),dp(8),dp(4))}
        val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;isIndeterminate=true}
        fun roundcube(){
            val current=view.url?.let{Uri.parse(it)}
            val token=current?.takeIf{allowed(it)}?.let{WebmailSession.tokenFromPath(it.path)}
            if(current!=null&&token!=null){redirected=true;view.loadUrl("https://${current.encodedAuthority}$token/3rdparty/roundcube/index.php")}
            else toast("Nejdříve se přihlaste do Webmailu.")
        }
        fun copyDiagnostics(){
            val report=(trace+"Blokované požadavky: $blocked"+"WebView: ${view.width}×${view.height} px; poslední průběh $lastProgress%").joinToString("\n")
            val clipboard=getSystemService(android.content.ClipboardManager::class.java)
            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Webmail diagnostika",report));toast("Diagnostika zkopírována.")
        }
        controls.addView(button("←"){dialog.dismiss()},LinearLayout.LayoutParams(dp(48),-2))
        controls.addView(text("Roundcube",18,fg,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,-2,1f))
        controls.addView(button("⋮"){
            val choices=arrayOf("Znovu SSO (přímý port 2096)","SSO přes proxy (443)","Otevřít Roundcube", "Ruční přihlášení", "Ruční přihlášení v prohlížeči", "Kopírovat diagnostiku", "Ruční login přes proxy (443)")
            AlertDialog.Builder(this).setTitle("Webmail").setItems(choices){_,i->when(i){
                0->reopen{openMailbox(p,address,true)}
                1->reopen{openMailbox(p,address,false)}
                2->roundcube()
                3->reopen{showWebmail(p,address,null)}
                4->openLink(directOrigin)
                5->copyDiagnostics()
                6->reopen{showWebmail(p,address,null,true)}
            }}.show()
        },LinearLayout.LayoutParams(dp(48),-2))
        container.addView(text(address,12,secondary).apply{gravity=Gravity.CENTER;maxLines=1})
        container.addView(progress,LinearLayout.LayoutParams(-1,dp(3)))
        container.addView(feedback,LinearLayout.LayoutParams(-1,-2))
        val retry=linear(false).apply{visibility=View.GONE}
        retry.addView(button("Znovu SSO"){reopen{openMailbox(p,address,true)}},LinearLayout.LayoutParams(0,-2,1f))
        retry.addView(button("Diagnostika"){copyDiagnostics()},LinearLayout.LayoutParams(0,-2,1f))
        container.addView(retry,LinearLayout.LayoutParams(-1,-2))
        container.addView(view,LinearLayout.LayoutParams(-1,0,1f))
        view.setBackgroundColor(Color.WHITE)
        view.settings.apply{
            javaScriptEnabled=true;domStorageEnabled=true;loadsImagesAutomatically=true
            useWideViewPort=true;loadWithOverviewMode=true
            allowFileAccess=false;allowContentAccess=false
            mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically=false;setSupportMultipleWindows(false)
            cacheMode=WebSettings.LOAD_DEFAULT;saveFormData=false
            if(Build.VERSION.SDK_INT>=33&&applicationInfo.targetSdkVersion>=33)setAlgorithmicDarkeningAllowed(false)
        }
        WebView.setWebContentsDebuggingEnabled(false)
        val cookies=CookieManager.getInstance();cookies.setAcceptCookie(true);cookies.setAcceptThirdPartyCookies(view,true)
        fun showError(message:String){
            if(disposed||failed)return
            note("CHYBA: $message");failed=true;loading=false;progress.visibility=View.GONE
            feedback.text=message;feedback.visibility=View.VISIBLE;retry.visibility=View.VISIBLE
            view.stopLoading()
        }
        val timeout=Runnable{if(loading&&!disposed)showError("Časový limit webmailu (45 s), průběh ${view.progress} %. Zkopírujte diagnostiku.")}
        fun beginLoading(){
            if(disposed)return
            if(!loading){timer.removeCallbacks(timeout);timer.postDelayed(timeout,45000L)}
            failed=false;loading=true;lastProgress=-1;progress.isIndeterminate=true;progress.visibility=View.VISIBLE
            feedback.text="Načítám webmail…";feedback.visibility=View.VISIBLE;retry.visibility=View.GONE
        }
        view.webViewClient=object:WebViewClient(){
            override fun shouldOverrideUrlLoading(v:WebView,request:WebResourceRequest):Boolean{
                if(allowed(request.url)){if(request.isForMainFrame)note("Navigace: ${safeLocation(request.url)}");return false}
                if(request.isForMainFrame)showError("Nepovolené přesměrování: ${safeLocation(request.url)}")
                return true
            }
            override fun shouldInterceptRequest(v:WebView,request:WebResourceRequest):WebResourceResponse?{
                val scheme=request.url.scheme.orEmpty().lowercase(java.util.Locale.ROOT)
                if(!request.isForMainFrame&&scheme in setOf("data","blob","about"))return null
                if(allowed(request.url))return null
                val target=safeLocation(request.url)
                v.post{if(!disposed){blocked++;if(blocked<=10)note("Blokováno: $target");if(request.isForMainFrame)showError("Nepovolený cíl: $target")}}
                return WebResourceResponse("text/plain","UTF-8",403,"Blocked",emptyMap(),java.io.ByteArrayInputStream(byteArrayOf()))
            }
            override fun onPageStarted(v:WebView,url:String,favicon:Bitmap?){
                if(disposed||failed)return
                val u=Uri.parse(url);if(!allowed(u)){showError("Nepovolený cíl: ${safeLocation(u)}");return}
                navigation++;note("Start: ${safeLocation(u)}");beginLoading()
            }
            override fun onPageCommitVisible(v:WebView,url:String){note("Obsah vykreslen: ${safeLocation(Uri.parse(url))}")}
            override fun onPageFinished(v:WebView,url:String){
                if(disposed||failed||v.url!=url)return
                val u=Uri.parse(url);if(!allowed(u)){showError("Nepovolený cíl: ${safeLocation(u)}");return}
                val token=WebmailSession.tokenFromPath(u.path);val path=u.path.orEmpty()
                note("Dokončeno: ${safeLocation(u)}; cookies ${if(cookies.getCookie(url).isNullOrBlank())"ne" else "ano"}")
                // The home screen may require a deliberate jump to Roundcube. Never replay the SSO POST.
                if(!redirected&&token!=null&&path.startsWith("$token/webmail")){
                    redirected=true;cookies.flush();note("Přechod z Webmail Home do Roundcube")
                    v.loadUrl("https://${u.encodedAuthority}$token/3rdparty/roundcube/index.php");return
                }
                loading=false;timer.removeCallbacks(timeout);progress.visibility=View.GONE;cookies.flush()
                val currentNavigation=navigation
                var domAnswered=false
                timer.postDelayed({if(!disposed&&!failed&&!domAnswered&&navigation==currentNavigation&&v.url==url)showError("Stránka se načetla, ale WebView nevrátil stav DOM. Zkopírujte diagnostiku.")},8000L)
                // Classify only page structure, not email text, passwords or URL parameters.
                v.evaluateJavascript("(function(){return [document.readyState,!!document.body,!!(document.body&&document.body.children.length),!!document.querySelector('input[type=password]')].join('|');})()") { result ->
                    if(disposed||failed||navigation!=currentNavigation||v.url!=url)return@evaluateJavascript
                    domAnswered=true
                    val state=result.orEmpty().trim('"').takeIf{it.matches(Regex("(loading|interactive|complete)\\|(true|false)\\|(true|false)\\|(true|false)"))} ?: "neznámý";note("DOM: $state")
                    val empty=state.contains("|false|") && (state.startsWith("complete|false")||state.startsWith("complete|true|false"))
                    val login=state.endsWith("|true")||path.trimEnd('/').endsWith("/login")||token==null
                    if(session!=null&&login){
                        feedback.text="Kontroluji přesměrování SSO…";feedback.visibility=View.VISIBLE
                        timer.postDelayed({if(!disposed&&!failed&&navigation==currentNavigation&&v.url==url)showError("SSO nedokončeno: server zobrazuje přihlášení nebo nevrátil platnou relaci.")},3500L)
                    }
                    else if(empty){showError("Webmail vrátil prázdnou stránku. Zkopírujte diagnostiku.")}
                    else {feedback.visibility=View.GONE;retry.visibility=View.GONE}
                }
            }
            override fun onReceivedError(v:WebView,request:WebResourceRequest,error:android.webkit.WebResourceError){
                if(request.isForMainFrame)showError("Síťová chyba ${error.errorCode}: ${safeLocation(request.url)}")
                else if(blocked<10)note("Chyba zdroje ${error.errorCode}: ${safeLocation(request.url)}")
            }
            override fun onReceivedHttpError(v:WebView,request:WebResourceRequest,response:WebResourceResponse){
                if(request.isForMainFrame)showError("HTTP ${response.statusCode}: ${safeLocation(request.url)}")
                else if(blocked<10)note("HTTP ${response.statusCode} (zdroj): ${safeLocation(request.url)}")
            }
            override fun onReceivedSslError(v:WebView,handler:android.webkit.SslErrorHandler,error:android.net.http.SslError){
                handler.cancel();showError("TLS chyba ${error.primaryError}: ${safeLocation(Uri.parse(error.url.orEmpty()))}")
            }
            override fun onRenderProcessGone(v:WebView,detail:android.webkit.RenderProcessGoneDetail):Boolean{
                note("Proces WebView ukončen; crash=${detail.didCrash()}")
                rendererGone=true;copyDiagnostics();dialog.dismiss();return true
            }
        }
        view.webChromeClient=object:WebChromeClient(){
            override fun onProgressChanged(v:WebView,newProgress:Int){
                if(loading&&!disposed&&!failed){progress.isIndeterminate=false;progress.progress=newProgress;if(newProgress==100||newProgress/25>lastProgress/25){note("Průběh $newProgress %");lastProgress=newProgress}}
            }
        }
        dialog.setContentView(container)
        dialog.setOnDismissListener{
            disposed=true;timer.removeCallbacks(timeout);if(!rendererGone){view.stopLoading();view.clearHistory();view.clearCache(true)}
            container.removeView(view);view.destroy();webmail=null;webmailDialog=null;webmailLoading=true
            android.webkit.WebStorage.getInstance().deleteAllData()
            cookies.removeAllCookies{
                cookies.flush();webmailLoading=false
                if(!isFinishing&&!isDestroyed&&active?.id==p.id)afterClose?.invoke()
            }
        }
        dialog.window?.apply{
            addFlags(android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bg))
            setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            if(Build.VERSION.SDK_INT>=30)setDecorFitsSystemWindows(false)
        }
        container.setOnApplyWindowInsetsListener{v,insets->
            if(Build.VERSION.SDK_INT>=30){val bars=insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout() or android.view.WindowInsets.Type.ime());v.setPadding(bars.left,bars.top,bars.right,bars.bottom)}
            else v.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        dialog.show();dialog.window?.setLayout(-1,-1);container.requestApplyInsets()
        timer.postDelayed(timeout,45000L)
        note("Čištění cookies před přihlášením")
        cookies.removeAllCookies{
            if(!disposed&&!failed&&webmail===view){
                cookies.flush();note("Cookies vyčištěny");beginLoading()
                if(session!=null){note("POST /login na ${safeLocation(Uri.parse(session.loginUrl))}");view.postUrl(session.loginUrl,session.postBody())}
                else view.loadUrl(origin)
            }
        }
    }
    private fun emailActions(address:String){if(!address.contains('@')){toast("Systémová schránka — změna není nabízena.");return};val actions=arrayOf("Změnit heslo","Změnit kvótu","Pozastavit příjem","Obnovit příjem","Pozastavit odesílání","Obnovit odesílání","Smazat schránku");val fs=arrayOf("passwd_pop","edit_pop_quota","suspend_incoming","unsuspend_incoming","suspend_outgoing","unsuspend_outgoing","delete_pop");AlertDialog.Builder(this).setTitle(address).setItems(actions){_,i->if(i<2)emailForm(address,fs[i])else{val p=active?:return@setItems;confirm("${actions[i]}: $address? ${if(i==6)"E-maily mohou být trvale odstraněny." else ""}"){val params=if(i==6)mapOf("email" to address.substringBefore('@'),"domain" to address.substringAfter('@'))else mapOf("email" to address);mutate(p,"Email",fs[i],params)}}}.show()}
    private fun emailForm(address:String?,fn:String){val p=active?:return;val layout=linear().apply{setPadding(dp(18),dp(12),dp(18),dp(12))};val mail=field(layout,"Název schránky",address?.substringBefore('@')?:"");val domain=field(layout,"Doména",address?.substringAfter('@')?:"");if(address!=null){mail.isEnabled=false;domain.isEnabled=false};val password=if(fn!="edit_pop_quota")field(layout,"Nové heslo","",true) else null;val quota=if(fn!="passwd_pop")field(layout,"Kvóta v MB (0 = neomezeně)","1024")else null
        AlertDialog.Builder(this).setTitle(if(address==null)"Nová schránka" else "Upravit $address").setView(layout).setNegativeButton("Zrušit",null).setPositiveButton("Pokračovat"){_,_->val params=mutableMapOf("email" to mail.text.toString().trim(),"domain" to domain.text.toString().trim());if(params.values.any{it.isBlank()}||password?.text?.isBlank()==true||quota?.text?.toString()?.toIntOrNull()?.let{it<0}==true||(quota!=null&&quota.text.toString().toIntOrNull()==null)){toast("Vyplňte všechny údaje a platnou kvótu.");return@setPositiveButton};password?.let{params["password"]=it.text.toString()};quota?.let{params["quota"]=it.text.toString()};confirm("Provést změnu pro ${params["email"]}@${params["domain"]}?"){mutate(p,"Email",fn,params)}}.show()
    }
    private fun mutate(p:Profile,m:String,f:String,params:Map<String,String>,legacy:Boolean=false){
        if(active?.id!=p.id){toast("Aktivní profil se změnil. Operace nebyla odeslána.");return}
        status.text="Provádím změnu…"
        worker.execute{val result=runCatching{Api(p).call(m,f,params,true,legacy)};runOnUiThread{
            if(result.isSuccess) vault.clearCache(p.id)
            if(!isDestroyed&&active?.id==p.id){
                if(result.isSuccess){resetProfileAfterWrite();toast("Operace potvrzena serverem.");draw();preload()}
                else{status.text=errorMessage(result.exceptionOrNull()!!);toast(status.text.toString())}
            }
        }}
    }
    private fun resetProfileAfterWrite(){syncEpoch++;cache.clear();cacheTime=0;syncPending=0;syncErrors.clear()}
    private fun files(){val p=active?:return;title(body,"Správce souborů");val path=field(body,"Cesta (prázdná = domovský adresář)",dir);val nav=row(body);nav.addView(button("Otevřít"){dir=path.text.toString();draw()},LinearLayout.LayoutParams(0,-2,1f));nav.addView(button("↑ O úroveň výš"){val d=dir.trimEnd('/');dir=if(d.isBlank()||d==home)home else d.substringBeforeLast('/',"");draw()},LinearLayout.LayoutParams(0,-2,1f));val options=row(body);options.addView(button("+ Složka"){simpleInput("Nová složka","Název"){name->if(validFileName(name))confirm("Vytvořit složku $name?"){mutate(p,"Fileman","mkdir",mapOf("path" to dir.ifBlank{"."},"name" to name,"permissions" to "0755"),true)}}},LinearLayout.LayoutParams(0,-2,1f));options.addView(button("Nahrát soubor"){pendingUpload=p to dir.ifBlank{"."};startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="*/*";addCategory(Intent.CATEGORY_OPENABLE)},101)},LinearLayout.LayoutParams(0,-2,1f));addButton(body,"+ Nový soubor"){simpleInput("Nový soubor","Název"){name->if(validFileName(name))confirm("Vytvořit soubor $name?"){mutate(p,"Fileman","mkfile",mapOf("path" to dir.ifBlank{"."},"name" to name,"permissions" to "0644"),true)}}};addButton(body,if(hidden)"Skrýt skryté soubory" else "Zobrazit skryté soubory"){hidden=!hidden;draw()};val list=linear();body.addView(list)
        val params=mutableMapOf("show_hidden" to if(hidden)"1" else "0","include_mime" to "1","include_permissions" to "1");if(dir.isNotBlank())params["dir"]=dir
        task(work={Api(p).call("Fileman","list_files",params)},done={data->val items=jsonItems(data,"files");if(items.isEmpty())list.addView(text("Prázdný adresář.",14,secondary));items.sortedWith(compareBy<JSONObject>{if(isDirectory(it))0 else 1}.thenBy{it.optString("file",it.optString("name"))}).forEach{j->val name=j.optString("file",j.optString("name",j.optString("fullpath").substringAfterLast('/')));if(name.isBlank()||name=="."||name=="..")return@forEach;val full=j.optString("fullpath",if(dir.isBlank())name else "${dir.trimEnd('/')}/$name");val folder=isDirectory(j);val c=card(list);iconHeading(c,name,if(folder)R.drawable.ic_folder else R.drawable.ic_file,16);c.addView(text("${j.optString("size","")}  ${j.optString("permissions","")}",12,secondary));c.setOnClickListener{if(folder){dir=full;draw()}else fileActions(p,full,name,j)};c.setOnLongClickListener{fileActions(p,full,name,j);true}}},failed={list.addView(text(it,14,secondary))})
    }
    private fun isDirectory(j:JSONObject)=j.optString("type").lowercase() in listOf("dir","directory","folder") || j.optString("mimetype")=="httpd/unix-directory"
    private fun validFileName(s:String):Boolean{val ok=s.isNotBlank()&&s!="."&&s!=".."&&s.none{it=='/'||it=='\\'||it=='\n'||it=='\r'||it=='|' };if(!ok)toast("Neplatný název.");return ok}
    private fun simpleInput(title:String,label:String,value:String="",on:(String)->Unit){val l=linear().apply{setPadding(dp(18),dp(12),dp(18),dp(12))};val e=field(l,label,value);AlertDialog.Builder(this).setTitle(title).setView(l).setNegativeButton("Zrušit",null).setPositiveButton("Pokračovat"){_,_->on(e.text.toString())}.show()}
    private fun fileOperation(p:Profile,op:String,full:String,dest:String?=null,metadata:String?=null){
        try{val params=FilePaths.operation(op,full,home,dest,metadata);confirm("$op: $full"+(dest?.let{" → $it"}?:"")+(metadata?.let{" ($it)"}?:"")+"\nServer: ${p.name}. Změna může přepsat existující data."){mutate(p,"Fileman","fileop",params,true)}}catch(e:Exception){toast(errorMessage(e))}
    }
    private fun fileActions(p:Profile,full:String,name:String,j:JSONObject){
        val options=mutableListOf("Přejmenovat","Kopírovat","Přesunout","Změnit oprávnění (CHMOD)","Komprimovat ZIP","Přesunout do koše")
        if(!isDirectory(j)){options.add(0,"Otevřít textový editor");options.add(1,"Stáhnout jako text");if(name.lowercase().endsWith(".zip")||name.lowercase().endsWith(".tar.gz"))options.add("Rozbalit archiv")}
        AlertDialog.Builder(this).setTitle(name).setItems(options.toTypedArray()){_,i->when(options[i]){
            "Otevřít textový editor"->readText(p,full,name,false)
            "Stáhnout jako text"->readText(p,full,name,true)
            "Přejmenovat"->simpleInput("Přejmenovat","Nový název",name){new->if(validFileName(new)){val dest=full.substringBeforeLast('/',"").let{if(it.isBlank())new else "$it/$new"};fileOperation(p,"rename",full,dest)}}
            "Kopírovat","Přesunout"->simpleInput(options[i],"Cílová cesta relativní k home"){dest->fileOperation(p,if(options[i]=="Kopírovat")"copy" else "move",full,dest)}
            "Změnit oprávnění (CHMOD)"->simpleInput("Oprávnění","Oktalová hodnota","0644"){mode->fileOperation(p,"chmod",full,metadata=mode)}
            "Komprimovat ZIP"->fileOperation(p,"compress",full)
            "Rozbalit archiv"->fileOperation(p,"extract",full)
            "Přesunout do koše"->fileOperation(p,"trash",full)
        }}.show()
    }
    private fun readText(p:Profile,full:String,name:String,download:Boolean){val parent=full.substringBeforeLast('/',dir.ifBlank{"."});task(work={val result=Api(p).call("Fileman","get_file_content",mapOf("dir" to parent,"file" to name,"to_charset" to "utf-8"));val j=result as? JSONObject ?: error("Soubor nelze otevřít jako text.");if(!j.has("content")||j.isNull("content"))error("Server neposkytl textový obsah.");j.getString("content")},done={content->if(download){pendingText=p to content;startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{type="text/plain";addCategory(Intent.CATEGORY_OPENABLE);putExtra(Intent.EXTRA_TITLE,name)},102)}else{val l=linear();val edit=field(l,"$parent/$name",content,false,true);edit.typeface=Typeface.MONOSPACE;edit.minLines=12;val scroll=ScrollView(this);scroll.addView(l);AlertDialog.Builder(this).setTitle("Textový editor").setView(scroll).setNegativeButton("Zrušit",null).setPositiveButton("Uložit"){_,_->confirm("Přepsat $full? Doporučujeme předem zálohovat."){mutate(p,"Fileman","save_file_content",mapOf("dir" to parent,"file" to name,"content" to edit.text.toString(),"from_charset" to "utf-8","to_charset" to "utf-8"))}}.show()}})}
    private fun tools(){title(body,"Všechny nástroje");val search=field(body,"Vyhledat nástroj nebo API");val buttons=row(body);buttons.addView(button("Vlastní API požadavek"){console()},LinearLayout.LayoutParams(0,-2,1f));buttons.addView(button("Import OpenAPI"){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="*/*";addCategory(Intent.CATEGORY_OPENABLE)},103)},LinearLayout.LayoutParams(0,-2,1f));addButton(body,"Diagnostika API (pouze čtení)"){diagnostics()};linkButton(body,"Oficiální cPanel API dokumentace",R.drawable.ic_globe,"https://api.docs.cpanel.net/");addButton(body,"O aplikaci"){showAbout()};addButton(body,"Stav služeb"){showExtra(5)};addButton(body,"Kontakt a podpora"){showExtra(6)};val list=linear();body.addView(list)
        fun show(q:String){list.removeAllViews();(Catalog.tools+imported).distinctBy{it.id}.filter{(it.title+" "+it.id+" "+it.group+" "+it.description).contains(q,true)}.groupBy{it.group}.forEach{(group,items)->list.addView(text(group,19,secondary,true));items.forEach{t->val c=card(list);val r=row(c);r.addView(iconView(toolIcon(t)),LinearLayout.LayoutParams(dp(26),dp(26)).apply{marginEnd=dp(10)});val label=linear();r.addView(label,LinearLayout.LayoutParams(0,-2,1f));label.addView(text(t.title,16,fg,true));label.addView(text(t.id+(if(t.legacy)" · API 2" else " · UAPI"),11,secondary));if(t.description.isNotBlank())label.addView(text(t.description,12,secondary));label.setOnClickListener{openTool(t)};c.setOnClickListener{openTool(t)};c.isFocusable=true;r.addView(button(if(t.id in favorites())"★" else "☆"){toggle(t)})}}}
        watch(search){show(it)};show("")
    }
    private fun diagnostics(){val p=active?:return
        val probes=Catalog.probes
        task(label="Ověřuji ${probes.size} API funkcí…",work={val lines=mutableListOf<String>();var ok=0
            for(probe in probes){val outcome=runCatching{Api(p).call(probe.module,probe.function,probe.params,legacy=probe.legacy)}
                if(outcome.isSuccess){ok++;lines.add("OK  ${probe.module}/${probe.function}")}
                else {val e=outcome.exceptionOrNull()!!;val note=when(probe.module){ "Cron"->" (Cron nemá UAPI, volá se přes API 2; na některých serverech je pro API token zakázaný.)"; "LangPHP"->" (Ověřuje se php_get_installed_versions; php_get_vhost_versions je funkce pro resellery.)"; else->"" };lines.add("NEOVĚŘENO  ${probe.module}/${probe.function}: ${errorMessage(e)}$note");if(e is java.io.IOException || errorMessage(e).contains("HTTP 401") || errorMessage(e).contains("HTTP 403"))break}
            };"Úspěšné: $ok / ${probes.size}\nProvedeno: ${lines.size}\n\n"+lines.joinToString("\n")
        },done={report->AlertDialog.Builder(this).setTitle("Diagnostika • ${p.name}").setMessage(report).setPositiveButton("Zavřít",null).show()})
    }
    private fun openTool(t:Tool){when(t.id){"Email/list_pops_with_disk"->{page=1;draw()};"Fileman/list_files"->{page=2;draw()};else->console(t)}}
    // Nabídky pro rozbalovací pole: domény a schránky z cache přehledu,
    // databáze, uživatelé a PHP verze se načtou ze serveru při otevření nástroje.
    private var suggestionCache = mutableMapOf<String, List<String>>()
    private fun domainsFromCache(): List<String> {
        val d = cache["domains"] as? JSONObject ?: return listOfNotNull(mainDomain().takeIf { it.isNotBlank() })
        val out = mutableListOf<String>()
        valueOf(d, "main_domain").takeIf { it.isNotBlank() }?.let { out.add(it) }
        for (key in listOf("addon_domains", "sub_domains", "parked_domains")) {
            val arr = d.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { out.add(it) }
        }
        return out.distinct()
    }
    private fun emailsFromCache(): List<String> =
        jsonItems(cache["email"]).map { mailboxAddress(it) }.filter { it.contains('@') }.distinct().sorted()
    private fun extractValues(data: Any?, vararg keys: String): List<String> {
        val items = when (data) {
            is JSONArray -> jsonItems(data)
            is JSONObject -> listOf("versions", "data", "files").firstNotNullOfOrNull { data.optJSONArray(it) }?.let { jsonItems(it) } ?: jsonItems(data)
            else -> emptyList()
        }
        return items.mapNotNull { j -> keys.firstNotNullOfOrNull { k -> valueOf(j, k).takeIf { it.isNotBlank() } } }.distinct().sorted()
    }
    private fun choiceField(parent: LinearLayout, spec: ParamSpec, values: List<String>, initial: String = ""): () -> String {
        parent.addView(text(spec.label + if (spec.required) " *" else "", 13, secondary))
        val input = AutoCompleteTextView(this).apply {
            setTextColor(fg); setHintTextColor(secondary); hint = "Vyberte nebo zadejte…"; isSaveEnabled = false
            setText(initial); setPadding(dp(10), dp(10), dp(10), dp(10)); background = shape()
            threshold = 0
            setAdapter(ArrayAdapter(this@MainActivity, android.R.layout.simple_dropdown_item_1line, values.toMutableList()))
            setOnClickListener { if (adapter.count > 0) showDropDown() }
            setOnFocusChangeListener { _, hasFocus -> if (hasFocus && adapter.count > 0) showDropDown() }
        }
        parent.addView(input, LinearLayout.LayoutParams(-1, -2))
        parent.addView(text(spec.hint, 12, secondary))
        return { input.text.toString().trim() }
    }
    private fun loadSuggestions(p: Profile, t: Tool, adapters: MutableMap<String, ArrayAdapter<String>>) {
        val needDb = t.params.any { it.kind == ParamKind.DATABASE }
        val needUser = t.params.any { it.name == "user" }
        val needPhp = t.params.any { it.name == "version" }
        if (!needDb && !needUser && !needPhp) return
        worker.execute {
            val fetched = mutableMapOf<String, List<String>>()
            if (needDb) runCatching { Api(p).call("Mysql", "list_databases") }.onSuccess { fetched["database"] = extractValues(it, "db", "database", "name") }
            if (needUser) runCatching { Api(p).call("Mysql", "list_users") }.onSuccess { fetched["user"] = extractValues(it, "user", "name") }
            if (needPhp) runCatching { Api(p).call("LangPHP", "php_get_installed_versions") }.onSuccess { fetched["version"] = extractValues(it, "version", "name") }
            runOnUiThread {
                if (isDestroyed || active?.id != p.id) return@runOnUiThread
                fetched.forEach { (key, values) -> suggestionCache[key] = values }
                adapters.forEach { (name, adapter) ->
                    val values = when (name) { "database", "name" -> fetched["database"]; "user" -> fetched["user"]; "version" -> fetched["version"]; else -> null } ?: return@forEach
                    adapter.apply { clear(); addAll(values); notifyDataSetChanged() }
                }
                if (fetched.isNotEmpty()) toast("Nabídky načteny ze serveru.")
            }
        }
    }
    private fun console(t: Tool? = null) {
        val p = active ?: return
        if (t == null) { customConsole(p); return }
        val l = linear().apply { setPadding(dp(16), dp(10), dp(16), dp(10)) }
        l.addView(text("Nástroj • ${p.name}", 14, secondary))
        l.addView(text("${t.module}/${t.function}" + if (t.legacy) " · API 2 (starší rozhraní)" else " · UAPI", 13, blue, true))
        if (t.description.isNotBlank()) l.addView(text(t.description, 14, secondary))
        l.addView(text(if (t.write) "Tato operace mění hosting – před spuštěním se zobrazí potvrzení." else "Pouze čtení – nic se nemění.", 13, secondary))
        val getters = linkedMapOf<String, () -> String>()
        val adapters = mutableMapOf<String, ArrayAdapter<String>>()
        // Výchozí nabídky z dat, která už aplikace zná (přehled, schránky).
        val known = mapOf(
            "domain" to domainsFromCache(), "vhost" to domainsFromCache(), "vhost-0" to domainsFromCache(),
            "zone" to domainsFromCache(), "email" to emailsFromCache(), "account" to emailsFromCache(),
            "fwdemail" to emailsFromCache(), "address" to emailsFromCache(), "forwarder" to emailsFromCache()
        )
        for (spec in t.params) {
            val initial = if (t.id == "StatsBar/get_stats" && spec.name == "display") Catalog.stats else ""
            when {
                spec.kind == ParamKind.SECRET -> {
                    val e = field(l, spec.label + if (spec.required) " *" else "", "", true)
                    l.addView(text(spec.hint, 12, secondary)); getters[spec.name] = { e.text.toString() }
                }
                spec.kind == ParamKind.NUMBER -> {
                    val e = field(l, spec.label + if (spec.required) " *" else "", "")
                    e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                    l.addView(text(spec.hint, 12, secondary)); getters[spec.name] = { e.text.toString().trim() }
                }
                spec.kind == ParamKind.CHOICE || spec.kind == ParamKind.DOMAIN || spec.kind == ParamKind.EMAIL || spec.kind == ParamKind.DATABASE -> {
                    val values = when {
                        spec.options.isNotEmpty() -> spec.options
                        spec.name == "version" -> suggestionCache["version"] ?: emptyList()
                        spec.name == "database" || spec.name == "name" && t.module == "Mysql" -> suggestionCache["database"] ?: emptyList()
                        spec.name == "user" -> suggestionCache["user"] ?: emptyList()
                        else -> known[spec.name] ?: emptyList()
                    }
                    val get = choiceField(l, spec, values, initial)
                    // Adapter pro pozdější doplnění nabídek ze serveru.
                    val view = l.getChildAt(l.childCount - 2) as? AutoCompleteTextView
                    (view?.adapter as? ArrayAdapter<String>)?.let { adapters[spec.name] = it }
                    getters[spec.name] = get
                }
                else -> {
                    val e = field(l, spec.label + if (spec.required) " *" else "", "")
                    l.addView(text(spec.hint, 12, secondary)); getters[spec.name] = { e.text.toString().trim() }
                }
            }
        }
        if (t.params.isEmpty()) l.addView(text("Tento nástroj nepotřebuje žádné parametry – stačí ho spustit.", 14, secondary))
        addButton(l, "Načíst nabídky ze serveru") { loadSuggestions(p, t, adapters) }
        l.addView(text("Přístupový token se nikde nezobrazuje. Citlivé údaje (hesla, tokeny) se posílají šifrovaně metodou POST.", 13, secondary))
        val scroll = ScrollView(this); scroll.addView(l)
        loadSuggestions(p, t, adapters)
        AlertDialog.Builder(this).setTitle(t.title).setView(scroll).setNegativeButton("Zrušit", null).setPositiveButton(if (t.write) "Připravit změnu" else "Spustit") { _, _ ->
            try {
                val params = linkedMapOf<String, String>()
                for (spec in t.params) {
                    val v = getters[spec.name]?.invoke().orEmpty()
                    if (spec.required && v.isBlank()) { toast("Vyplňte: ${spec.label}."); return@setPositiveButton }
                    if (v.isNotEmpty()) params[spec.name] = v
                }
                val post = t.write || t.params.any { it.secret }
                val summary = if (params.isEmpty()) "bez parametrů" else params.entries.joinToString("\n") { (k, v) ->
                    val spec = t.params.find { it.name == k }
                    "${spec?.label ?: k}: ${if (spec?.secret == true) "•••" else v}"
                }
                confirm("Server: ${p.url}\n${if (post) "POST" else "GET"} ${if (t.legacy) "API 2" else "UAPI"} ${t.module}/${t.function}\n\n$summary\n\n${if (t.write) "Operace může změnit hosting. " else ""}Pokračovat?") {
                    task(label = "Volám ${t.module}/${t.function}…", work = { Api(p).call(t.module, t.function, params, post, t.legacy) }, done = { result ->
                        if (post) { resetProfileAfterWrite(); vault.clearCache(p.id); preload() }
                        resultDialog("${t.module}/${t.function}", result)
                    })
                }
            } catch (e: Exception) { toast("Neplatné parametry: ${errorMessage(e)}") }
        }.show()
    }
    private fun customConsole(p: Profile) {
        val l = linear().apply { setPadding(dp(16), dp(10), dp(16), dp(10)) }
        l.addView(text("Vlastní API požadavek (pokročilé) • ${p.name}", 14, secondary))
        l.addView(text("Jen když nástroj v seznamu chybí. Modul a funkci zadejte přesně podle dokumentace cPanelu.", 13, secondary))
        val m = field(l, "Modul", ""); val f = field(l, "Funkce", "")
        val legacy = CheckBox(this).apply { text = "cPanel API 2 (legacy)"; setTextColor(fg) }; l.addView(legacy)
        val extra = field(l, "Další parametry (JSON objekt)", "{}", false, true)
        val write = CheckBox(this).apply { text = "POST (změna / citlivé parametry)"; setTextColor(fg); isChecked = true }; l.addView(write)
        l.addView(text("Před každým voláním potvrďte skutečný endpoint. Některé funkce závisí na verzi, oprávněních a pluginech serveru. API konzole nezobrazuje přístupový token.", 13, secondary))
        val scroll = ScrollView(this); scroll.addView(l)
        AlertDialog.Builder(this).setTitle("Vlastní API požadavek").setView(scroll).setNegativeButton("Zrušit", null).setPositiveButton("Připravit") { _, _ ->
            try {
                val module = Endpoint.checkName(m.text.toString().trim()); val fn = Endpoint.checkName(f.text.toString().trim())
                val obj = JSONObject(extra.text.toString()); val params = linkedMapOf<String, String>()
                obj.keys().forEach { k -> val v = obj.get(k); params[k] = if (v is JSONObject || v is JSONArray) v.toString() else v.toString() }
                require(params.keys.none { it.startsWith("cpanel_jsonapi_") }) { "Rezervovaný parametr." }
                val post = write.isChecked || params.keys.any { Regex("(?i)pass|secret|token|content|key").containsMatchIn(it) }
                confirm("Server: ${p.url}\n${if (post) "POST" else "GET"} ${if (legacy.isChecked) "API 2" else "UAPI"} $module/$fn\nOperace může změnit hosting. Pokračovat?") {
                    task(label = "Volám $module/$fn…", work = { Api(p).call(module, fn, params, post, legacy.isChecked) }, done = { result -> if (post) { resetProfileAfterWrite(); vault.clearCache(p.id); preload() }; resultDialog("$module/$fn", result) })
                }
            } catch (e: Exception) { toast("Neplatné parametry: ${errorMessage(e)}") }
        }.show()
    }
    private fun resultDialog(title:String,value:Any?){val l=linear().apply{setPadding(dp(14),dp(10),dp(14),dp(10))};renderData(l,value);val scroll=ScrollView(this);scroll.addView(l);AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton("Zavřít",null).show()}
    private fun importSchema(uri:Uri){task(label="Načítám OpenAPI…",work={val raw=contentResolver.openInputStream(uri)?.use{Api.bounded(it,20*1024*1024)}?:error("Soubor nelze otevřít.");val root=JSONObject(String(raw,Charsets.UTF_8));val paths=root.getJSONObject("paths");val list=mutableListOf<Tool>();paths.keys().forEach{path->val parts=path.trim('/').split('/');if(parts.size==2&&parts.all{it.matches(Regex("[A-Za-z][A-Za-z0-9_]*"))}){val item=paths.getJSONObject(path);val op=item.optJSONObject("get")?:item.optJSONObject("post");if(op!=null){val fields=mutableListOf<String>();val params=op.optJSONArray("parameters")?:JSONArray();for(i in 0 until params.length()){val prm=params.optJSONObject(i)?:continue;if(prm.optString("in")=="query")fields.add(prm.optString("name"))};list.add(Tool(group = "OpenAPI · ${parts[0]}", title = op.optString("summary", parts[1]), module = parts[0], function = parts[1], description = "Importováno z OpenAPI schématu během této relace.", params = fields.map { ParamSpec(it, it, "Parametr z OpenAPI schématu.") }, write = true))}}};require(list.isNotEmpty()){"JSON neobsahuje podporované UAPI endpointy."};list},done={imported=it;toast("Importováno ${it.size} endpointů pro tuto relaci.");draw()})}
    private fun profilesDialog(){val names=profiles.map{it.name+" · "+it.user}+"+ Přidat server";AlertDialog.Builder(this).setTitle("Serverové profily").setItems(names.toTypedArray()){_,i->if(i==profiles.size)profileEditor(null)else{val p=profiles[i];try{vault.save(profiles,p.id);active=p;resetProfile();restoreCache();page=0;draw();preload()}catch(e:Exception){toast(errorMessage(e))}}}.setNegativeButton("Zrušit",null).show()}
    private fun profileEditor(p:Profile?){val l=linear().apply{setPadding(dp(16),dp(10),dp(16),dp(10))};val scroll=ScrollView(this);scroll.addView(l);val dialog=AlertDialog.Builder(this).setView(scroll).setNegativeButton("Zrušit",null).create();onboarding(l,p){dialog.dismiss()};dialog.show()}
    private fun showExtra(next:Int){if(page !in 4..6)previousPage=page;page=next;draw()}
    private fun supportLinks(parent:LinearLayout){
        iconHeading(parent,"Kontakt a podpora",R.drawable.ic_mail,21)
        linkButton(parent,"Zákaznická podpora – e-mail",R.drawable.ic_mail,"mailto:developers@stranky.dev")
        linkButton(parent,"STRÁNKY.DEV – web",R.drawable.ic_globe,"https://stranky.dev/")
        linkButton(parent,"WhatsApp · +420 607 422 554",R.drawable.ic_whatsapp,"https://wa.me/420607422554")
        linkButton(parent,"Facebook",R.drawable.ic_facebook,"https://fb.me/stranky.dev")
        addButton(parent,"Stav služeb"){showExtra(5)}
    }
    private fun serviceStatus(){
        addButton(body,"← Zpět"){leaveAbout()};title(body,"Stav služeb")
        if(statusData==null){val saved=settings.getString("service_status_json",null);if(saved!=null)runCatching{statusData=ServiceStatus.parse(saved);statusFetched=settings.getLong("service_status_time",0)}}
        addButton(body,"Aktualizovat stav"){loadServiceStatus()}
        val data=statusData
        if(statusProblem!=null)body.addView(text("${statusProblem} ${if(data!=null)"Zobrazuji poslední známý stav." else "Stav není známý."}",14,secondary,true))
        if(statusBusy)body.addView(text("Načítám stav…",12,secondary))
        if(data==null){body.addView(text("Stav služeb zatím nebyl načten.",14,secondary));return}
        val msg=valueOf(data,"message");if(msg.isNotBlank())card(body).addView(text(msg,15,fg))
        val updated=valueOf(data,"updated_at");body.addView(text("Aktualizace poskytovatele: ${updated.ifBlank{"neuvedena"}}",12,secondary))
        if(statusFetched>0)body.addView(text("Načteno: "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(statusFetched)),12,secondary))
        val items=data.getJSONArray("services")
        for(i in 0 until items.length()){
            val j=items.getJSONObject(i);val (label,color)=when(j.optString("status")){
                "ok"->"V provozu" to Color.parseColor(if(dark)"#4ADE80" else "#15803D")
                "degraded"->"Omezený provoz" to Color.parseColor(if(dark)"#FBBF24" else "#92400E")
                "maintenance"->"Plánovaná údržba" to blue
                "outage"->"Výpadek" to Color.parseColor(if(dark)"#F87171" else "#B91C1C")
                else->"Neznámý stav" to secondary
            }
            val c=card(body);val id=when(j.optString("id")){"web","dns"->R.drawable.ic_globe;"mail_in","mail_out","webmail"->R.drawable.ic_mail;"database"->R.drawable.ic_database;"ftp"->R.drawable.ic_folder;"backup"->R.drawable.ic_archive;else->R.drawable.ic_server}
            iconHeading(c,j.optString("name"),id,16);c.addView(text("● $label",14,color,true));val note=valueOf(j,"message");if(note.isNotBlank())c.addView(text(note,13,secondary))
        }
        body.addView(text("Zdroj: STRÁNKY.DEV · ručně zveřejňovaný stav, nikoli živý monitoring.",12,secondary))
    }
    private fun loadServiceStatus(){
        if(statusBusy)return;statusBusy=true
        if(page==5){body.removeAllViews();serviceStatus()}
        worker.execute{val result=runCatching{ServiceStatus.fetch()};runOnUiThread{
            if(isDestroyed)return@runOnUiThread
            statusBusy=false
            result.onSuccess{statusData=it;statusFetched=System.currentTimeMillis();statusProblem=null;settings.edit().putString("service_status_json",it.toString()).putLong("service_status_time",statusFetched).apply()}.onFailure{statusProblem=errorMessage(it)}
            if(unlocked&&page==5){body.removeAllViews();serviceStatus()}
        }}
    }
    private fun settingsDialog(){val choices=arrayOf("Přidat / přepnout server","Upravit aktuální profil","Odebrat aktuální profil","Tmavý režim","Světlý režim","Podle systému","O aplikaci","Zabezpečení (otisk / PIN)","Zamknout a ukončit",if(animated)"Vypnout animované pozadí" else "Zapnout animované pozadí","Stav služeb","Kontakt a podpora","Zkontrolovat aktualizace");AlertDialog.Builder(this).setTitle("Nastavení").setItems(choices){_,i->when(i){12->checkForUpdate(manual=true);0->profilesDialog();1->profileEditor(active);2->{val p=active?:return@setItems;confirm("Odebrat místní profil ${p.name}? Token na serveru zůstane platný."){try{val next=profiles.filterNot{it.id==p.id};vault.save(next,next.firstOrNull()?.id?:"");vault.clearCache(p.id);profiles=next.toMutableList();active=next.firstOrNull();resetProfile();restoreCache();page=0;draw();preload()}catch(e:Exception){toast(errorMessage(e))}}};in 3..5->{settings.edit().putString("theme",listOf("dark","light","system")[i-3]).apply();dark=when(i){3->true;4->false;else->(resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES};draw()};6->showAbout();7->securitySettings();8->{if(lockEnabled)finishAndRemoveTask()else securitySettings()};9->{settings.edit().putBoolean("animated_background",!animated).apply();draw()};10->showExtra(5);11->showExtra(6)}}.show()}
    @Deprecated("Legacy activity result used for compatibility") override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(!unlocked)return;val uri=data?.data;if(resultCode!=RESULT_OK||uri==null){pendingUpload=null;pendingText=null;return};when(requestCode){101->{val pending=pendingUpload;pendingUpload=null;if(pending==null||pending.first.id!=active?.id)return;val(p,d)=pending;var name="upload";contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())name=it.getString(0)};if(!validFileName(name))return;confirm("Nahrát $name do $d na ${p.name}? Soubor může přepsat existující položku."){task(label="Nahrávám…",work={contentResolver.openInputStream(uri)?.use{Api(p).upload(d,name,it)}?:error("Soubor nelze otevřít.")},done={toast("Nahráno.");draw()})}};102->{val pending=pendingText;pendingText=null;if(pending==null||pending.first.id!=active?.id)return;task(label="Ukládám do telefonu…",work={contentResolver.openOutputStream(uri,"wt")?.use{it.write(pending.second.toByteArray(Charsets.UTF_8))}?:error("Soubor nelze uložit.")},done={toast("Text uložen.")})};103->importSchema(uri)}}
}
