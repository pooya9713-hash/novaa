package com.nova.assistant

import com.nova.assistant.core.Action
import com.nova.assistant.core.CommandValidator
import com.nova.assistant.core.TextUtil
import com.nova.assistant.phone.IntentParser
import com.nova.assistant.voice.WakeWordEngine
import org.junit.Assert.*
import org.junit.Test

class IntentParserTest {
    @Test fun smsWithText() {
        assertEquals(Action.SendSms("علی", "سلام"), IntentParser.parse("نوا به علی پیام بده سلام"))
    }
    @Test fun smsWithoutText() {
        assertEquals(Action.SendSms("علی", null), IntentParser.parse("می‌خوام به علی پیام بدم"))
    }
    @Test fun englishSms() {
        assertEquals(Action.SendSms("ali", "hello"), IntentParser.parse("send a message to ali saying hello"))
    }
    @Test fun callFa() { assertEquals(Action.Call("علی"), IntentParser.parse("به علی زنگ بزن")) }
    @Test fun alarmPersianDigits() { assertEquals(Action.SetAlarm(7, 30), IntentParser.parse("آلارم ساعت ۷ و نیم")) }
    @Test fun alarmPm() { assertEquals(Action.SetAlarm(19, 0), IntentParser.parse("آلارم ساعت 7 شب")) }
    @Test fun openApp() { assertEquals(Action.OpenApp("camera"), IntentParser.parse("open camera")) }
    @Test fun yesNo() {
        assertTrue(IntentParser.isYes("آره")); assertTrue(IntentParser.isNo("نه نکن")); assertFalse(IntentParser.isYes("نه"))
    }
    @Test fun sensitiveNeedsConfirmation() {
        assertTrue(Action.SendSms("a", "b").needsConfirmation); assertTrue(Action.Call("a").needsConfirmation)
        assertFalse(Action.ShowTime.needsConfirmation)
    }
    @Test fun validatorRejectsBad() {
        assertNotNull(CommandValidator.validate(Action.SetAlarm(25, 0)))
        assertNotNull(CommandValidator.validate(Action.SendSms("", "x")))
        assertNull(CommandValidator.validate(Action.Call("علی")))
    }
    @Test fun wakeWordFuzzy() {
        val p = listOf("سلام نوا", "hey nova")
        assertTrue(WakeWordEngine.matches("سلام نوا", p, 0.7f))
        assertTrue(WakeWordEngine.matches("hey Nova what time is it", p, 0.7f))
        assertFalse(WakeWordEngine.matches("امروز هوا خوبه", p, 0.7f))
    }
    @Test fun normalizesDigitsAndZwnj() { assertEquals("می خوام 12", TextUtil.norm("می\u200cخوام ۱۲")) }
}
