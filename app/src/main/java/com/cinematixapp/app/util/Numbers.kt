package com.cinematixapp.app.util

/**
 * أرقام لاتينية في اللغتين.
 *
 * الكتالوج يعرض أرقامه لاتينية، و%d ينسّق بلغة الجهاز: في العربية يصبح ٢،
 * فيظهر "إعداد الحساب (٢/3)" بأرقام مختلطة. النصوص تحمل %s، والرقم يُمرَّر
 * من هنا. toString على Int يعطي أرقاماً لاتينية مهما كانت اللغة.
 */
fun num(value: Int): String = value.toString()

fun num(value: Long): String = value.toString()
