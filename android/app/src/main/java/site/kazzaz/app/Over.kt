package site.kazzaz.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/** نوافذ بملء الشاشة داخل التطبيق نفسه. نافذة النظام (Dialog) تُقص من الأسفل في أندرويد 15 وما بعده تحت أزرار الهاتف */
object Over {
    class Item { var close: () -> Unit = {}; var body by mutableStateOf<@Composable () -> Unit>({}) }
    private val l = mutableStateListOf<Item>()
    fun add(i: Item) { l += i }
    fun drop(i: Item) { l -= i }
    @Composable fun Host() = l.forEach { i -> key(i) { BackHandler { i.close() }; Box(Modifier.fillMaxSize().pointerInput(i) { detectTapGestures { } }) { i.body() } } }
}

@Composable fun Full(close: () -> Unit, body: @Composable () -> Unit) { val i = remember { Over.Item() }
    SideEffect { i.close = close; i.body = body }
    DisposableEffect(i) { Over.add(i); onDispose { Over.drop(i) } } }
