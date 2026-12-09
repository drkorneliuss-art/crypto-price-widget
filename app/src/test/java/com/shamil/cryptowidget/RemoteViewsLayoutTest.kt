package com.shamil.cryptowidget

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Статическая проверка разметок виджета: только классы, которые RemoteViews разрешает
 * (иначе лаунчер покажет «Не удалось загрузить виджет»). Ровно эта ошибка была в v1.1:
 * в ws_single_* стояла распорка <View>.
 */
class RemoteViewsLayoutTest {
    private val allowed = setOf(
        "FrameLayout", "LinearLayout", "RelativeLayout", "GridLayout",
        "AnalogClock", "Button", "Chronometer", "ImageButton", "ImageView", "ProgressBar", "TextView",
        "ViewFlipper", "ListView", "GridView", "StackView", "AdapterViewFlipper", "ViewStub",
    )

    private fun layoutDir(): File =
        listOf(File("src/main/res/layout"), File("app/src/main/res/layout")).first { it.isDirectory }

    private fun widgetLayouts(): List<File> =
        layoutDir().listFiles()!!.filter { it.name.startsWith("ws_") && it.name.endsWith(".xml") }.sortedBy { it.name }

    @Test
    fun allWidgetLayoutsUseOnlyRemoteViewsClasses() {
        val files = widgetLayouts()
        assertTrue("ожидалось 13 разметок, найдено ${files.size}", files.size >= 13)
        val bad = ArrayList<String>()
        val dbf = DocumentBuilderFactory.newInstance()
        for (f in files) {
            val all = dbf.newDocumentBuilder().parse(f).getElementsByTagName("*")
            for (i in 0 until all.length) {
                val tag = all.item(i).nodeName
                if (tag !in allowed) bad.add("${f.name}: <$tag>")
            }
        }
        assertTrue("недопустимые для RemoteViews элементы: $bad", bad.isEmpty())
    }

    @Test
    fun singleLayoutsHaveAllBoundIds() {
        val need = listOf("widget_root", "content", "bg_image", "btn_edit", "status_time", "s_ticker", "s_badge", "s_label",
            "s_price", "s_c1h", "s_c24h", "s_c7d", "s_pnl_block", "s_pnl", "s_meta", "s_charts", "s_chart24_box",
            "s_chart7_box", "s_spark24", "s_spark7")
        for (f in widgetLayouts().filter { it.name.startsWith("ws_single_") }) {
            val text = f.readText()
            val missing = need.filter { !text.contains("@+id/$it\"") }
            assertTrue("${f.name}: нет id $missing", missing.isEmpty())
        }
    }
}
