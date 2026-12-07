val v = Cuerpo(c) { x, y ->
                lp?.let {
                    val m = c.resources.displayMetrics
                    it.x = x.coerceIn(0, m.widthPixels - (d * ANCHO).toInt())
                    it.y = y.coerceIn((d * 30).toInt(), m.heightPixels - (d * ALTO).toInt())
                    runCatching { w.updateViewLayout(ventana, it) }
                }
            }