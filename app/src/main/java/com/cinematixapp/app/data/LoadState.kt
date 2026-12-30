package com.cinematixapp.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import com.cinematixapp.app.R

/**
 * حالة تحميل لها نهاية دائماً.
 *
 * الفرق بينها وبين [UiState] أن [Empty] و[Failed] ليستا استثناءين: كل طلب
 * ينتهي بواحدة من أربع، ولا يوجد مسار يترك [Loading] بعد انتهاء الطلب.
 */
sealed class Load<out T> {
    object Loading : Load<Nothing>()
    data class Content<T>(val data: T, val stale: Boolean) : Load<T>()
    object Empty : Load<Nothing>()
    data class Failed(val message: String, val messageRes: Int? = null) : Load<Nothing>()
}

/** أول نتيجة: سقف أوسع، فالإقلاع البارد على شبكة ضعيفة ليس فشلاً */
const val LOAD_FIRST_RESULT_TIMEOUT_MS = 20_000L

/** بقية الشاشات */
const val LOAD_TIMEOUT_MS = 15_000L

/**
 * يحوّل أي تدفق بيانات إلى [Load] بحالة نهائية مضمونة.
 *
 * الضمانات، وكلها بالبناء لا بالانضباط:
 *  1. [Load.Loading] تُرسل أولاً.
 *  2. حالة نهائية واحدة بالضبط: `settled` يمنع الثانية.
 *  3. مؤقّت مستقل يضمن ألا تبقى [Load.Loading] بعد [timeoutMs] حتى لو لم
 *     يصِل أي انبعاث إطلاقاً — وهو الحال مع مستمع فشل قبل أول لقطة.
 *  4. الكولكشن الذي ينتهي بلا نتيجة يُعطي [Load.Empty]، لا [Load.Loading].
 *  5. المؤقّت يُلغى في `finally`: نجاحاً، فشلاً، مهلة، أو إلغاءً من الأعلى.
 *
 * المهلة هنا **زمن أول نتيجة**، لا عمر المستمع: مستمع Firestore شغّال يجب
 * ألا يُقتل بعد عشرين ثانية. بعد أول نتيجة يمرّ كل تحديث لاحق.
 *
 * @param isEmpty ما يُعدّ «لا شيء» في هذا التدفق؛ القائمة الفارغة افتراضاً
 */
fun <T> Flow<DataWithMetadata<T>>.asLoad(
    timeoutMs: Long = LOAD_TIMEOUT_MS,
    isEmpty: (T) -> Boolean = { it is Collection<*> && it.isEmpty() }
): Flow<Load<T>> = channelFlow {
    send(Load.Loading)
    var settled = false
    val watchdog = launch {
        delay(timeoutMs)
        if (!settled) {
            settled = true
            send(Load.Failed("", R.string.load_timeout))
        }
    }
    try {
        collect { wrapper ->
            val empty = isEmpty(wrapper.data)
            if (!settled) {
                settled = true
                watchdog.cancel()
                send(
                    if (empty) Load.Empty
                    else Load.Content(wrapper.data, wrapper.isFromCache)
                )
            } else if (!empty) {
                // تحديث لاحق: لا يهبط بمحتوى معروض إلى فراغ
                send(Load.Content(wrapper.data, wrapper.isFromCache))
            }
        }
        if (!settled) {
            settled = true
            send(Load.Empty)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (!settled) {
            settled = true
            send(Load.Failed(e.message.orEmpty(), R.string.home_load_failed_title))
        }
    } finally {
        watchdog.cancel()
    }
}

/** تحويل إلى نوع الواجهة القائم، حتى تُحوَّل الشاشات تدريجياً */
fun Load<List<Content>>.toUiState(): UiState = when (this) {
    is Load.Loading -> UiState.Loading
    is Load.Content -> UiState.Success(data)
    is Load.Empty -> UiState.Empty
    is Load.Failed -> UiState.Error(message, messageRes)
}
