package com.localbypass.app.state

import org.json.JSONArray
import org.json.JSONObject

/** Элемент главного экрана: фото-стикер (kind = "photo") или текст (kind = "text"). x и y — доли экрана. */
data class Element(
    val id: String,
    val kind: String,
    val x: Float,
    val y: Float,
    val sizeDp: Int,
    val shape: String = "cookie",
    val text: String = "",
    val path: String = "",
    val alpha: Float = 1f,
) {
    companion object {
        fun listToJson(list: List<Element>): String {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(
                    JSONObject()
                        .put("id", e.id)
                        .put("kind", e.kind)
                        .put("x", e.x.toDouble())
                        .put("y", e.y.toDouble())
                        .put("size", e.sizeDp)
                        .put("shape", e.shape)
                        .put("text", e.text)
                        .put("path", e.path)
                        .put("alpha", e.alpha.toDouble())
                )
            }
            return arr.toString()
        }

        fun listFromJson(s: String): List<Element> = try {
            val arr = JSONArray(s)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Element(
                    id = o.getString("id"),
                    kind = o.getString("kind"),
                    x = o.getDouble("x").toFloat(),
                    y = o.getDouble("y").toFloat(),
                    sizeDp = o.getInt("size"),
                    shape = o.optString("shape", "cookie"),
                    text = o.optString("text", ""),
                    path = o.optString("path", ""),
                    alpha = o.optDouble("alpha", 1.0).toFloat(),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
