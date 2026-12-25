package com.lladlam.melox.core.plugin

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PluginHttpResponseLimitTest {
    @Test fun responseLimitDefaultsAndAcceptsBoundedOverrides() {
        assertEquals(65536, PluginHttpBroker.responseLimit(JSONObject()))
        assertEquals(1, PluginHttpBroker.responseLimit(JSONObject().put("maxResponseBytes", 1)))
        assertEquals(98304, PluginHttpBroker.responseLimit(JSONObject().put("maxResponseBytes", 98304)))
    }

    @Test fun invalidResponseLimitsAreRejected() {
        for (value in listOf(0, -1, 98305, "65536", 1.5, true, JSONObject.NULL)) {
            assertThrows(IllegalArgumentException::class.java) {
                PluginHttpBroker.responseLimit(JSONObject().put("maxResponseBytes", value))
            }
        }
    }
}
