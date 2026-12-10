package dev.stranky.panel
import org.junit.Test
import org.junit.Assert.*
class FilePathsTest {
    @Test fun homeRelative(){assertEquals("public_html/a.txt",FilePaths.relative("/home/example/public_html/a.txt","/home/example"))}
    @Test fun rejectsAmbiguity(){listOf("a,b","../a","/home/other/a","a//b").forEach{assertTrue(runCatching{FilePaths.relative(it,"/home/example")}.isFailure)}}
    @Test fun chmod(){assertEquals("0644",FilePaths.operation("chmod","a.txt","",metadata="0644")["metadata"]);assertTrue(runCatching{FilePaths.operation("chmod","a.txt","",metadata="9999")}.isFailure)}
    @Test fun copy(){assertEquals(mapOf("op" to "copy","sourcefiles" to "a.txt","doubledecode" to "0","destfiles" to "b.txt"),FilePaths.operation("copy","a.txt","", "b.txt"))}
}
