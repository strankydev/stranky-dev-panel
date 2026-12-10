import dev.stranky.panel.*
fun main(){
 check(Endpoint.normalize("cpanel.stranky.dev")=="https://cpanel.stranky.dev:2083")
 check(Endpoint.form(mapOf("email" to "a+b@x.cz"))=="email=a%2Bb%40x.cz")
 listOf("http://x.cz","https://x.cz/a","https://a:b@x.cz").forEach{check(runCatching{Endpoint.normalize(it)}.isFailure)}
 check(FilePaths.relative("/home/demos/public_html/a.txt","/home/demos")=="public_html/a.txt")
 listOf("a,b","../a","/home/other/a","a//b").forEach{check(runCatching{FilePaths.relative(it,"/home/demos")}.isFailure)}
 check(FilePaths.operation("chmod","a.txt","",metadata="0644")["metadata"]=="0644")
 check(runCatching{FilePaths.operation("chmod","a.txt","",metadata="9999")}.isFailure)
 check(FilePaths.operation("copy","a.txt","", "b.txt")["destfiles"]=="b.txt")
 check(Catalog.probes.size==15)
 println("PASS: endpoint, encoding, file paths, permissions, diagnostics; ${Catalog.tools.size} API presets")
}
