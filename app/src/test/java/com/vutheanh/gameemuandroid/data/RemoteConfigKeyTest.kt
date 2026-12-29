package com.vutheanh.gameemuandroid.data

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteConfigKeyTest {
    @Test
    fun everyKeyHasExactlyOneXmlDefault() {
        val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/xml/remote_config_defaults.xml"))
        val nodes = xml.getElementsByTagName("key")
        val xmlKeys = List(nodes.length) { nodes.item(it).textContent.trim() }

        assertEquals("Key trùng trong remote_config_defaults.xml", xmlKeys.size, xmlKeys.toSet().size)
        // Position (FlowKit) và Ad (AdKit) lấy mặc định từ assets của SDK, không nằm trong XML.
        val sdkKeys = (RemoteConfigKey.Position.entries + RemoteConfigKey.Ad.entries).map { it.name }.toSet()
        val expected = enumKeys(RemoteConfigKey::class.java) - sdkKeys
        assertEquals("XML phải có đúng các key RemoteConfigKey ngoài Position, Ad", expected.sorted(), xmlKeys.sorted())
    }

    // Duyệt cả nhóm con lồng nhiều tầng.
    private fun enumKeys(type: Class<*>): List<String> = type.declaredClasses.flatMap { nested ->
        if (nested.isEnum) checkNotNull(nested.enumConstants).map { (it as Enum<*>).name } else enumKeys(nested)
    }
}
