package dev.stranky.panel

/** API 2 fileop treats commas as separators; never accept an ambiguous single path. */
object FilePaths {
    fun relative(path: String, home: String): String {
        require(path.isNotBlank() && path.none { it in charArrayOf(',', '\r', '\n', '\u0000', '\\') }) { "Cesta obsahuje nepodporované znaky." }
        val base = home.trimEnd('/')
        val rel = if (path.startsWith('/')) {
            require(base.startsWith('/') && path.startsWith("$base/")) { "Cesta musí být uvnitř domovského adresáře." }
            path.removePrefix("$base/")
        } else path
        require(rel.split('/').none { it.isBlank() || it == "." || it == ".." }) { "Zadejte přesnou cestu relativní k domovskému adresáři." }
        return rel
    }
    fun operation(op:String, source:String, home:String, destination:String?=null, metadata:String?=null):Map<String,String> {
        require(op in setOf("rename","copy","move","trash","chmod","extract","compress"))
        val result=linkedMapOf("op" to op,"sourcefiles" to relative(source,home),"doubledecode" to "0")
        if(op in setOf("rename","copy","move")) result["destfiles"]=relative(requireNotNull(destination),home)
        if(op=="chmod") { require(metadata?.matches(Regex("0?[0-7]{3}"))==true){"Oprávnění musí mít tvar 0644 nebo 755."};result["metadata"]=metadata!! }
        if(op=="compress") result["metadata"]="zip"
        return result
    }
}
