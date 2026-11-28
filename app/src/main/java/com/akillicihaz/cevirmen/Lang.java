package com.akillicihaz.cevirmen;

import java.util.Locale;

/** Uygulamanın konuştuğu iki dil. */
enum Lang {
    TR("tr", "Turkish", new Locale("tr", "TR"),
            "Dinliyorum…",
            "Konuşmak için bayrağa basılı tutun",
            "Anlaşılamadı, tekrar deneyin"),
    BG("bg", "Bulgarian", new Locale("bg", "BG"),
            "Слушам…",
            "Задръжте знамето, докато говорите",
            "Не разбрах, опитайте отново");

    final String code;
    final String englishName;
    final Locale locale;
    final String listening;
    final String holdHint;
    final String notUnderstood;

    Lang(String code, String englishName, Locale locale,
         String listening, String holdHint, String notUnderstood) {
        this.code = code;
        this.englishName = englishName;
        this.locale = locale;
        this.listening = listening;
        this.holdHint = holdHint;
        this.notUnderstood = notUnderstood;
    }

    Lang other() {
        return this == TR ? BG : TR;
    }
}
