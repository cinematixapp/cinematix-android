package com.cinematixapp.app.ui.components

/**
 * اتجاه الحقل يتبع ما يُكتب فيه، لا اتجاه التطبيق.
 *
 * أول حرف له اتجاه يحكم: عربي أو عبري ← من اليمين، لاتيني ← من اليسار.
 * الأرقام والمسافات والعلامات محايدة فلا تحكم، والحقل الفارغ يعود إلى اتجاه
 * التطبيق (العربية). هذا ما يجعل اسماً إنجليزياً يُكتب ويُعرض من اليسار داخل
 * واجهة عربية، واسماً عربياً يُكتب ويُعرض من اليمين في نفس الحقل.
 */
fun followsRtl(text: String): Boolean {
    for (character in text) {
        when (Character.getDirectionality(character)) {
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
            else -> Unit
        }
    }
    return true
}
