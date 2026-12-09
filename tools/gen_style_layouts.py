"""Генерирует варианты разметки виджета для 6 визуальных стилей (RemoteViews не умеет менять шрифт)."""
STYLES = {
    "glass":    dict(font="sans-serif-medium", mono=False, rowpill="glass",     chips="filled",  badge="filled"),
    "flat":     dict(font="sans-serif",        mono=False, rowpill="none",      chips="filled",  badge="filled"),
    "outline":  dict(font="sans-serif-light",  mono=False, rowpill="none",      chips="outline", badge="outline"),
    "neon":     dict(font="sans-serif-condensed", mono=False, rowpill="none",   chips="outline", badge="outline"),
    "terminal": dict(font="monospace",         mono=True,  rowpill="terminal",  chips="none",    badge="none"),
    "gradient": dict(font="sans-serif",        mono=False, rowpill="glass",     chips="filled",  badge="filled"),
}

SHADOW = '''android:shadowColor="#66000000"
                    android:shadowDy="1"
                    android:shadowRadius="2"'''

def single(style, s):
    f = s["font"]
    light = "sans-serif-light" if style == "glass" else f
    term = s["mono"]
    sep = ""
    if term:
        sep = '''
            <TextView
                android:id="@+id/s_sep"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:fontFamily="monospace"
                android:maxLines="1"
                android:text="+--------------------------------------+"
                android:textColor="#6633FF66"
                android:textSize="9sp" />
'''
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Одиночный слот, стиль «{style}». Сгенерировано tools/gen_style_layouts.py -->
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/widget_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:animateLayoutChanges="true">

    <ImageView
        android:id="@+id/bg_image"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:contentDescription="@null"
        android:scaleType="fitXY" />

    <LinearLayout
        android:id="@+id/content"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical"
        android:paddingLeft="12dp"
        android:paddingTop="8dp"
        android:paddingRight="12dp"
        android:paddingBottom="6dp">

        <!-- Шапка: тикер, бейдж, карандаш -->
        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:gravity="center_vertical"
            android:orientation="horizontal">

            <TextView
                android:id="@+id/s_ticker"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:ellipsize="end"
                android:fontFamily="{f}"
                android:letterSpacing="0.04"
                {SHADOW}
                android:maxLines="1"
                android:text="BTC"
                android:textColor="#FFFFFFFF"
                android:textSize="15sp" />

            <TextView
                android:id="@+id/s_badge"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_marginLeft="8dp"
                android:fontFamily="{f}"
                android:paddingLeft="6dp"
                android:paddingTop="1dp"
                android:paddingRight="6dp"
                android:paddingBottom="1dp"
                android:text="LONG"
                android:textColor="#FF7BE3BB"
                android:textSize="10sp"
                android:visibility="gone" />

            <!-- Распорка. ВАЖНО: в RemoteViews нельзя использовать обычный <View> —
                 лаунчер не сможет загрузить виджет. Только разрешённые классы (TextView и т.п.). -->
            <TextView
                android:layout_width="0dp"
                android:layout_height="1dp"
                android:layout_weight="1" />

            <TextView
                android:id="@+id/s_label"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_marginRight="6dp"
                android:ellipsize="end"
                android:fontFamily="{light}"
                android:maxWidth="120dp"
                android:maxLines="1"
                android:textColor="#CCFFFFFF"
                android:textSize="11sp"
                android:visibility="gone" />

            <TextView
                android:id="@+id/btn_edit"
                android:layout_width="26dp"
                android:layout_height="26dp"
                android:gravity="center"
                android:text="✎"
                android:textColor="#CCFFFFFF"
                android:textSize="15sp" />
        </LinearLayout>
{sep}
        <!-- Цена и проценты -->
        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="2dp"
            android:gravity="center_vertical"
            android:orientation="horizontal">

            <TextView
                android:id="@+id/s_price"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:ellipsize="end"
                android:fontFamily="{f}"
                android:fontFeatureSettings="tnum"
                {SHADOW}
                android:maxLines="1"
                android:text="—"
                android:textColor="#FFFFFFFF"
                android:textSize="28sp" />

            <LinearLayout
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:gravity="end"
                android:orientation="vertical">

                <LinearLayout
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:orientation="horizontal">

                    <TextView
                        android:id="@+id/s_c1h"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginRight="4dp"
                        android:fontFamily="{f}"
                        android:fontFeatureSettings="tnum"
                        android:text="1ч —"
                        android:textColor="#CCFFFFFF"
                        android:textSize="11sp" />

                    <TextView
                        android:id="@+id/s_c24h"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:fontFamily="{f}"
                        android:fontFeatureSettings="tnum"
                        android:paddingLeft="6dp"
                        android:paddingRight="6dp"
                        android:text="24ч —"
                        android:textColor="#FFFFFFFF"
                        android:textSize="11sp" />
                </LinearLayout>

                <TextView
                    android:id="@+id/s_c7d"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="2dp"
                    android:fontFamily="{f}"
                    android:fontFeatureSettings="tnum"
                    android:text="7д —"
                    android:textColor="#CCFFFFFF"
                    android:textSize="11sp" />
            </LinearLayout>
        </LinearLayout>

        <!-- PNL -->
        <LinearLayout
            android:id="@+id/s_pnl_block"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="2dp"
            android:gravity="center_vertical"
            android:orientation="horizontal"
            android:visibility="gone">

            <TextView
                android:id="@+id/s_pnl"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:fontFamily="{f}"
                android:fontFeatureSettings="tnum"
                {SHADOW}
                android:maxLines="1"
                android:textColor="#FF7BE3BB"
                android:textSize="14sp" />

            <TextView
                android:id="@+id/s_meta"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_marginLeft="8dp"
                android:layout_weight="1"
                android:ellipsize="end"
                android:fontFamily="{light}"
                android:fontFeatureSettings="tnum"
                android:gravity="end"
                android:maxLines="1"
                android:textColor="#CCFFFFFF"
                android:textSize="10sp" />
        </LinearLayout>

        <!-- Графики -->
        <LinearLayout
            android:id="@+id/s_charts"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_marginTop="4dp"
            android:layout_weight="1"
            android:orientation="horizontal">

            <LinearLayout
                android:id="@+id/s_chart24_box"
                android:layout_width="0dp"
                android:layout_height="match_parent"
                android:layout_weight="1"
                android:orientation="vertical">

                <TextView
                    android:id="@+id/s_chart24_label"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:fontFamily="{light}"
                    android:text="график 24ч"
                    android:textColor="#AAFFFFFF"
                    android:textSize="9sp" />

                <ImageView
                    android:id="@+id/s_spark24"
                    android:layout_width="match_parent"
                    android:layout_height="0dp"
                    android:layout_weight="1"
                    android:contentDescription="@null"
                    android:scaleType="fitXY" />
            </LinearLayout>

            <LinearLayout
                android:id="@+id/s_chart7_box"
                android:layout_width="0dp"
                android:layout_height="match_parent"
                android:layout_marginLeft="8dp"
                android:layout_weight="1"
                android:orientation="vertical">

                <TextView
                    android:id="@+id/s_chart7_label"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:fontFamily="{light}"
                    android:text="график 7д"
                    android:textColor="#AAFFFFFF"
                    android:textSize="9sp" />

                <ImageView
                    android:id="@+id/s_spark7"
                    android:layout_width="match_parent"
                    android:layout_height="0dp"
                    android:layout_weight="1"
                    android:contentDescription="@null"
                    android:scaleType="fitXY" />
            </LinearLayout>
        </LinearLayout>

        <LinearLayout
            android:id="@+id/setup_hint"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:gravity="center"
            android:orientation="vertical"
            android:visibility="gone">

            <TextView
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:fontFamily="{f}"
                android:text="Нажмите, чтобы выбрать актив"
                android:textColor="#FFFFFFFF"
                android:textSize="14sp" />
        </LinearLayout>

        <TextView
            android:id="@+id/status_time"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:fontFamily="{light}"
            android:gravity="end"
            android:maxLines="1"
            android:textColor="#CCFFFFFF"
            android:textSize="10sp" />
    </LinearLayout>
</FrameLayout>
'''

def row(i, s):
    f = s["font"]
    bg = ""
    if s["rowpill"] == "glass":
        bg = 'android:background="@drawable/row_pill_bg"'
    return f'''
        <LinearLayout
            android:id="@+id/r{i}"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:layout_marginTop="1dp"
            android:layout_marginBottom="1dp"
            {bg}
            android:gravity="center_vertical"
            android:orientation="horizontal"
            android:paddingLeft="6dp"
            android:paddingRight="6dp">

            <LinearLayout
                android:layout_width="58dp"
                android:layout_height="wrap_content"
                android:orientation="vertical">

                <TextView
                    android:id="@+id/r{i}_ticker"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:ellipsize="end"
                    android:fontFamily="{f}"
                    android:maxLines="1"
                    android:textColor="#FFFFFFFF"
                    android:textSize="12sp" />

                <TextView
                    android:id="@+id/r{i}_sub"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:ellipsize="end"
                    android:fontFamily="{f}"
                    android:maxLines="1"
                    android:textColor="#AAFFFFFF"
                    android:textSize="8sp"
                    android:visibility="gone" />
            </LinearLayout>

            <TextView
                android:id="@+id/r{i}_price"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1.5"
                android:ellipsize="end"
                android:fontFamily="{f}"
                android:fontFeatureSettings="tnum"
                android:gravity="end"
                android:paddingRight="4dp"
                android:maxLines="1"
                android:textColor="#FFFFFFFF"
                android:textSize="12sp" 
                android:autoSizeTextType="uniform"
                android:autoSizeMinTextSize="7sp"
                android:autoSizeMaxTextSize="16sp"
                android:autoSizeStepGranularity="0.5sp" />

            <TextView
                android:id="@+id/r{i}_1h"
                android:layout_width="50dp"
                android:layout_height="wrap_content"
                android:fontFamily="{f}"
                android:fontFeatureSettings="tnum"
                android:gravity="end"
                android:maxLines="1"
                android:textColor="#CCFFFFFF"
                android:textSize="11sp" 
                android:paddingLeft="3dp" 
                android:autoSizeTextType="uniform"
                android:autoSizeMinTextSize="7sp"
                android:autoSizeMaxTextSize="16sp"
                android:autoSizeStepGranularity="0.5sp" />

            <TextView
                android:id="@+id/r{i}_24h"
                android:layout_width="52dp"
                android:layout_height="wrap_content"
                android:fontFamily="{f}"
                android:fontFeatureSettings="tnum"
                android:gravity="end"
                android:maxLines="1"
                android:textColor="#CCFFFFFF"
                android:textSize="11sp" 
                android:paddingLeft="3dp" 
                android:autoSizeTextType="uniform"
                android:autoSizeMinTextSize="7sp"
                android:autoSizeMaxTextSize="16sp"
                android:autoSizeStepGranularity="0.5sp" />

            <TextView
                android:id="@+id/r{i}_7d"
                android:layout_width="52dp"
                android:layout_height="wrap_content"
                android:fontFamily="{f}"
                android:fontFeatureSettings="tnum"
                android:gravity="end"
                android:maxLines="1"
                android:textColor="#CCFFFFFF"
                android:textSize="11sp" 
                android:paddingLeft="3dp" 
                android:autoSizeTextType="uniform"
                android:autoSizeMinTextSize="7sp"
                android:autoSizeMaxTextSize="16sp"
                android:autoSizeStepGranularity="0.5sp" />

            <TextView
                android:id="@+id/r{i}_pnl"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1.3"
                android:ellipsize="end"
                android:fontFamily="{f}"
                android:fontFeatureSettings="tnum"
                android:gravity="end"
                android:maxLines="1"
                android:textColor="#CCFFFFFF"
                android:textSize="11sp" 
                android:autoSizeTextType="uniform"
                android:autoSizeMinTextSize="7sp"
                android:autoSizeMaxTextSize="16sp"
                android:autoSizeStepGranularity="0.5sp" />

            <ImageView
                android:id="@+id/r{i}_spark"
                android:layout_width="44dp"
                android:layout_height="match_parent"
                android:layout_marginLeft="4dp"
                android:layout_marginTop="3dp"
                android:layout_marginBottom="3dp"
                android:contentDescription="@null"
                android:scaleType="fitXY"
                android:visibility="gone" />
        </LinearLayout>'''

def rows(style, s):
    f = s["font"]
    light = "sans-serif-light" if style == "glass" else f
    rs = "".join(row(i, s) for i in range(10))
    hdr_bg = ""
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Несколько слотов, стиль «{style}». Сгенерировано tools/gen_style_layouts.py -->
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/widget_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:animateLayoutChanges="true">

    <ImageView
        android:id="@+id/bg_image"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:contentDescription="@null"
        android:scaleType="fitXY" />

    <LinearLayout
        android:id="@+id/content"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical"
        android:paddingLeft="6dp"
        android:paddingTop="5dp"
        android:paddingRight="6dp"
        android:paddingBottom="4dp">

        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:gravity="center_vertical"
            android:orientation="horizontal"
            android:paddingLeft="6dp"
            android:paddingRight="2dp">

            <TextView
                android:id="@+id/total_pnl"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:fontFamily="{f}"
                android:fontFeatureSettings="tnum"
                android:maxLines="1"
                android:textColor="#FFFFFFFF"
                android:textSize="11sp" />

            <TextView
                android:id="@+id/btn_edit"
                android:layout_width="24dp"
                android:layout_height="22dp"
                android:gravity="center"
                android:text="✎"
                android:textColor="#CCFFFFFF"
                android:textSize="14sp" />
        </LinearLayout>

        <!-- Заголовок колонок (3+ слотов) -->
        <LinearLayout
            android:id="@+id/col_header"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:gravity="center_vertical"
            android:orientation="horizontal"
            android:paddingLeft="6dp"
            android:paddingRight="6dp"
            android:visibility="gone">

            <TextView
                android:layout_width="58dp"
                android:layout_height="wrap_content" />

            <TextView
                android:id="@+id/h_price"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1.5"
                android:fontFamily="{light}"
                android:gravity="end"
                android:paddingRight="4dp"
                android:text="Цена"
                android:textColor="#AAFFFFFF"
                android:textSize="9sp" 
                android:autoSizeTextType="uniform"
                android:autoSizeMinTextSize="7sp"
                android:autoSizeMaxTextSize="16sp"
                android:autoSizeStepGranularity="0.5sp" />

            <TextView
                android:id="@+id/h_1h"
                android:layout_width="50dp"
                android:layout_height="wrap_content"
                android:fontFamily="{light}"
                android:gravity="end"
                android:text="1ч"
                android:textColor="#AAFFFFFF"
                android:textSize="9sp" 
                android:paddingLeft="3dp" />

            <TextView
                android:id="@+id/h_24h"
                android:layout_width="52dp"
                android:layout_height="wrap_content"
                android:fontFamily="{light}"
                android:gravity="end"
                android:text="24ч"
                android:textColor="#AAFFFFFF"
                android:textSize="9sp" 
                android:paddingLeft="3dp" />

            <TextView
                android:id="@+id/h_7d"
                android:layout_width="52dp"
                android:layout_height="wrap_content"
                android:fontFamily="{light}"
                android:gravity="end"
                android:text="7д"
                android:textColor="#AAFFFFFF"
                android:textSize="9sp" 
                android:paddingLeft="3dp" />

            <TextView
                android:id="@+id/h_pnl"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1.3"
                android:fontFamily="{light}"
                android:gravity="end"
                android:text="PNL"
                android:textColor="#AAFFFFFF"
                android:textSize="9sp" 
                android:autoSizeTextType="uniform"
                android:autoSizeMinTextSize="7sp"
                android:autoSizeMaxTextSize="16sp"
                android:autoSizeStepGranularity="0.5sp" />

            <ImageView
                android:id="@+id/h_spark"
                android:layout_width="44dp"
                android:layout_height="1dp"
                android:layout_marginLeft="4dp"
                android:contentDescription="@null"
                android:visibility="gone" />
        </LinearLayout>
{rs}

        <TextView
            android:id="@+id/status_time"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:fontFamily="{light}"
            android:gravity="end"
            android:paddingRight="6dp"
            android:maxLines="1"
            android:textColor="#CCFFFFFF"
            android:textSize="9sp" />
    </LinearLayout>
</FrameLayout>
'''

import os
out = "app/src/main/res/layout"
for st, s in STYLES.items():
    open(f"{out}/ws_single_{st}.xml", "w").write(single(st, s))
    open(f"{out}/ws_rows_{st}.xml", "w").write(rows(st, s))
print("generated")
