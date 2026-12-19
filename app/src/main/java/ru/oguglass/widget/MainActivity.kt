package ru.oguglass.widget

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  setContentView(TextView(this).apply {
   text = "OGU Glass\n\nГруппа: 26Гео(б)ОМВТ\nИнститут наук о Земле · 1 курс\n\nВиджет установлен. Подключение актуального расписания ОГУ ещё настраивается."
   textSize = 18f
   setTextColor(0xFFFFFFFF.toInt())
   setPadding(32,48,32,32)
   setBackgroundColor(0xFF17171D.toInt())
  })
 }
}
