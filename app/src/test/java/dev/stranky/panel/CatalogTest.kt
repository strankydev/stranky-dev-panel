package dev.stranky.panel

import org.junit.Test
import org.junit.Assert.*

class CatalogTest {
    @Test fun everyToolHasDescriptionAndParams() {
        assertTrue(Catalog.tools.isNotEmpty())
        for (tool in Catalog.tools) {
            assertTrue("Popis chybí: ${tool.id}", tool.description.isNotBlank())
            assertEquals("Duplicitní parametr: ${tool.id}", tool.params.map { it.name }.distinct().size, tool.params.size)
            for (spec in tool.params) {
                assertTrue("Popisek parametru chybí: ${tool.id}/${spec.name}", spec.label.isNotBlank())
                assertTrue("Nápověda parametru chybí: ${tool.id}/${spec.name}", spec.hint.isNotBlank())
                assertTrue("Neplatný název parametru: ${tool.id}/${spec.name}", spec.name.matches(Regex("[A-Za-z][A-Za-z0-9_-]*")))
            }
        }
    }

    @Test fun cronHasNoUapiEquivalent() {
        // Cron::listcron / add_line / remove_line existují jen v API 2,
        // proto musí jít přes legacy cestu – jinak cPanel volání odmítne.
        val cron = Catalog.tools.filter { it.module == "Cron" }
        assertTrue(cron.isNotEmpty())
        assertTrue(cron.all { it.legacy })
        assertEquals("listcron", Catalog.tools.first { it.title == "Cron úlohy" }.function)
        val probe = Catalog.probes.first { it.module == "Cron" }
        assertEquals("listcron", probe.function)
        assertTrue(probe.legacy)
    }

    @Test fun langPhpProbeIsNotResellerOnly() {
        // php_get_vhost_versions vrací verze všech vhostů resellera a běžný
        // účet ho může odmítnout; diagnostika proto ověřuje
        // php_get_installed_versions, která funguje i pro běžný účet.
        val probe = Catalog.probes.first { it.module == "LangPHP" }
        assertEquals("php_get_installed_versions", probe.function)
        assertFalse(probe.legacy)
        val vhost = Catalog.tools.first { it.function == "php_get_vhost_versions" }
        assertFalse(vhost.params.first { it.name == "vhost" }.required)
    }

    @Test fun phpSetUsesVhostParam() {
        val set = Catalog.tools.first { it.function == "php_set_vhost_versions" }
        assertTrue(set.params.any { it.name == "vhost-0" })
        assertTrue(set.params.any { it.name == "version" })
    }

    @Test fun probesAreUniqueAndReadable() {
        assertEquals(15, Catalog.probes.size)
        assertEquals(Catalog.probes.map { "${it.module}/${it.function}" }.distinct().size, Catalog.probes.size)
        for (probe in Catalog.probes) {
            assertTrue(Endpoint.checkName(probe.module).isNotBlank())
            assertTrue(Endpoint.checkName(probe.function).isNotBlank())
        }
    }
}
