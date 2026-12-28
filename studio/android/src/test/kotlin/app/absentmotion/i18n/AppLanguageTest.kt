package app.absentmotion.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test fun vietnamesePhonesGetVietnameseAndOthersEnglish() {
        assertEquals(AppLanguage.Vietnamese, AppLanguage.preselect(listOf("vi-VN")))
        assertEquals(AppLanguage.English, AppLanguage.preselect(listOf("en-GB")))
        assertEquals(AppLanguage.English, AppLanguage.preselect(listOf("fr-FR")))
        assertEquals(AppLanguage.Vietnamese, AppLanguage.preselect(listOf("fr-FR", "vi-VN")))
    }
}
