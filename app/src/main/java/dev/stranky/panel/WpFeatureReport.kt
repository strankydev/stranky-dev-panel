package dev.stranky.panel

import org.json.JSONObject
import org.json.JSONArray

/** Advisory only: feature names vary across server versions. Do not expose raw API data. */
internal object WpFeatureReport {
    fun describe(data:Any?):String {
        var matches=0
        fun relevant(key:String):Boolean {
            val k=key.lowercase().filter{it.isLetterOrDigit()}
            return k.contains("wptoolkit")||k.contains("wpmanagement")||k.contains("wordpress")||k.contains("softaculous")
        }
        fun walk(value:Any?,depth:Int){
            if(depth>8)return
            when(value){
                is JSONObject->value.keys().forEach{k->if(relevant(k))matches++;val v=value.opt(k);if(v is String&&relevant(v))matches++;if(v is JSONObject||v is JSONArray)walk(v,depth+1)}
                is JSONArray->for(i in 0 until value.length()){val v=value.opt(i);if(v is String&&relevant(v))matches++;else walk(v,depth+1)}
            }
        }
        walk(data,0)
        return if(matches>0)"Nalezeny položky související s WordPress ($matches); stav povolení není tímto potvrzen." else "Nebyly rozpoznány položky WordPress; dostupnost nelze určit."
    }
}
