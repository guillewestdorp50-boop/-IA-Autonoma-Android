package com.vigia.cuaderno

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.util.Locale
import kotlin.math.*

data class RoutePoint(val lat: Double, val lon: Double)
data class PlannedRoute(
    val fromName: String,
    val toName: String,
    val start: RoutePoint,
    val end: RoutePoint,
    val distanceKm: Double,
    val durationSeconds: Double,
    val directKm: Double,
    val initialBearing: Double,
    val geometry: List<RoutePoint>
) {
    fun toJson(): String {
        val points = JSONArray()
        geometry.forEach { points.put(JSONArray().put(it.lat).put(it.lon)) }
        return JSONObject().put("fromName", fromName).put("toName", toName)
            .put("start", JSONArray().put(start.lat).put(start.lon))
            .put("end", JSONArray().put(end.lat).put(end.lon))
            .put("distanceKm", distanceKm).put("durationSeconds", durationSeconds)
            .put("directKm", directKm).put("initialBearing", initialBearing)
            .put("geometry", points).toString()
    }
}

object RoutePlanner {
    private fun request(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 25000
        connection.setRequestProperty("User-Agent", "VIGIA-Cuaderno-de-Campo/1.0 (Android)")
        connection.setRequestProperty("Accept", "application/json")
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("Servicio cartográfico respondió HTTP $code")
            body
        } finally { connection.disconnect() }
    }

    private fun geocode(query: String): Pair<String, RoutePoint> {
        val clean = query.trim()
        if (clean.isEmpty()) throw IllegalArgumentException("Escribí una localidad para buscarla.")
        // RUMBO prioriza Córdoba: las localidades sin provincia se resuelven dentro de Argentina.
        val qualified = when {
            clean.contains("argentina", ignoreCase = true) -> clean
            clean.contains("córdoba", ignoreCase = true) || clean.contains("cordoba", ignoreCase = true) -> "$clean, Argentina"
            clean.contains(",") -> clean
            else -> "$clean, Córdoba, Argentina"
        }
        val q = URLEncoder.encode(qualified, "UTF-8")
        val json = JSONArray(request("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=5&countrycodes=ar&q=$q"))
        if (json.length() == 0) throw IllegalArgumentException("No encontré «$qualified» en Argentina. Revisá el nombre de la localidad.")
        val preferred = (0 until json.length()).map { json.getJSONObject(it) }.firstOrNull {
            val display = it.optString("display_name")
            display.contains("Córdoba", ignoreCase = true) || display.contains("Cordoba", ignoreCase = true)
        } ?: json.getJSONObject(0)
        return preferred.optString("display_name", qualified) to RoutePoint(preferred.getDouble("lat"), preferred.getDouble("lon"))
    }

    fun calculate(from: String, to: String): PlannedRoute {
        // Mantener separados y con nombre explícito los dos extremos evita invertir DESDE/HASTA.
        val originResult = geocode(from)
        Thread.sleep(1100) // Nominatim usage policy: keep requests spaced.
        val destinationResult = geocode(to)
        val originPoint = originResult.second
        val destinationPoint = destinationResult.second
        val coords = "${originPoint.lon},${originPoint.lat};${destinationPoint.lon},${destinationPoint.lat}"
        val routeJson = JSONObject(request("https://router.project-osrm.org/route/v1/driving/$coords?overview=full&geometries=geojson&steps=true"))
        if (routeJson.optString("code") != "Ok") throw IllegalStateException("No hay una ruta vial disponible entre esas localidades.")
        val route = routeJson.getJSONArray("routes").getJSONObject(0)
        val raw = route.getJSONObject("geometry").getJSONArray("coordinates")
        val points = ArrayList<RoutePoint>(raw.length())
        for (i in 0 until raw.length()) {
            val p = raw.getJSONArray(i)
            points += RoutePoint(p.getDouble(1), p.getDouble(0))
        }
        // Algunas respuestas de proveedores pueden traer la geometría invertida: normalizarla
        // para que el primer punto siempre sea DESDE y el último siempre sea HASTA.
        if (points.size >= 2) {
            val forwardError = haversine(points.first(), originPoint) + haversine(points.last(), destinationPoint)
            val reverseError = haversine(points.first(), destinationPoint) + haversine(points.last(), originPoint)
            if (reverseError < forwardError) points.reverse()
        }
        return PlannedRoute(
            fromName = originResult.first,
            toName = destinationResult.first,
            start = originPoint,
            end = destinationPoint,
            distanceKm = route.getDouble("distance") / 1000.0,
            durationSeconds = route.getDouble("duration"),
            directKm = haversine(originPoint, destinationPoint),
            initialBearing = bearing(originPoint, destinationPoint),
            geometry = points
        )
    }

    private fun haversine(a: RoutePoint, b: RoutePoint): Double {
        val r = 6371.0088
        val p1 = Math.toRadians(a.lat); val p2 = Math.toRadians(b.lat)
        val dp = Math.toRadians(b.lat - a.lat); val dl = Math.toRadians(b.lon - a.lon)
        val h = sin(dp / 2).pow(2) + cos(p1) * cos(p2) * sin(dl / 2).pow(2)
        return 2 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    private fun bearing(a: RoutePoint, b: RoutePoint): Double {
        val p1 = Math.toRadians(a.lat); val p2 = Math.toRadians(b.lat)
        val dl = Math.toRadians(b.lon - a.lon)
        return (Math.toDegrees(atan2(sin(dl) * cos(p2), cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)) ) + 360.0) % 360.0
    }

    fun durationLabel(seconds: Double): String {
        val mins = (seconds / 60.0).roundToInt()
        return if (mins < 60) "$mins min" else String.format(Locale("es", "AR"), "%d h %02d min", mins / 60, mins % 60)
    }

    fun fromJson(raw: String): PlannedRoute {
        val o = JSONObject(raw)
        val a = o.getJSONArray("start"); val b = o.getJSONArray("end"); val g = o.getJSONArray("geometry")
        val points = (0 until g.length()).map { val p = g.getJSONArray(it); RoutePoint(p.getDouble(0), p.getDouble(1)) }
        return PlannedRoute(o.getString("fromName"), o.getString("toName"),
            RoutePoint(a.getDouble(0), a.getDouble(1)), RoutePoint(b.getDouble(0), b.getDouble(1)),
            o.getDouble("distanceKm"), o.getDouble("durationSeconds"), o.getDouble("directKm"),
            o.getDouble("initialBearing"), points)
    }

    fun mapHtml(route: PlannedRoute): String {
        val path = route.geometry.joinToString(",") { "[${it.lat},${it.lon}]" }
        val from = JSONObject.quote(route.fromName)
        val to = JSONObject.quote(route.toName)
        return """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"><link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"><style>html,body,#map{height:100%;width:100%;margin:0;padding:0;background:#e7e4d7;overflow:hidden;touch-action:none;-webkit-user-select:none;user-select:none}.leaflet-container{touch-action:none;overscroll-behavior:contain}.leaflet-control-attribution{font-size:9px}</style></head><body><div id="map"></div><script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script><script>
const map=L.map('map',{zoomControl:true,touchZoom:true,dragging:true,scrollWheelZoom:true,doubleClickZoom:true,boxZoom:true,keyboard:true,tap:true});L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'© OpenStreetMap contributors'}).addTo(map);
const path=[$path];const line=L.polyline(path,{color:'#365c42',weight:5,opacity:.9}).addTo(map);
L.marker([${route.start.lat},${route.start.lon}]).addTo(map).bindPopup('INICIO · DESDE: '+$from).bindTooltip('DESDE',{permanent:true,direction:'top'});
L.marker([${route.end.lat},${route.end.lon}]).addTo(map).bindPopup('DESTINO · HASTA: '+$to).bindTooltip('HASTA',{permanent:true,direction:'top'});
map.fitBounds(line.getBounds(),{padding:[28,28]});setTimeout(()=>map.invalidateSize(),120);
</script></body></html>"""
    }
}
