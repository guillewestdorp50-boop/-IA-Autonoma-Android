package com.vigia.cuaderno

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.*

/** Descarga una región del servicio topográfico TMS oficial del IGN y la empaqueta como MBTiles. */
object OfflineMapDownloader {
    private const val TILE_URL = "https://wms.ign.gob.ar/geoserver/gwc/service/tms/1.0.0/mapabase_topo@EPSG%3A3857@png"

    fun download(
        context: Context,
        latitude: Double,
        longitude: Double,
        radiusKm: Double,
        maxZoom: Int,
        progress: (Int, Int) -> Unit
    ): File {
        require(latitude in -80.0..80.0 && longitude in -180.0..180.0) { "Coordenadas fuera de rango." }
        require(radiusKm in 5.0..500.0) { "El radio debe estar entre 5 y 500 km." }
        require(maxZoom in 8..13) { "Elegí un detalle entre zoom 8 y 13." }

        val latDelta = radiusKm / 111.32
        val lonDelta = radiusKm / (111.32 * cos(Math.toRadians(latitude)).coerceAtLeast(0.15))
        val west = (longitude - lonDelta).coerceAtLeast(-180.0)
        val east = (longitude + lonDelta).coerceAtMost(180.0)
        val south = (latitude - latDelta).coerceAtLeast(-80.0)
        val north = (latitude + latDelta).coerceAtMost(80.0)

        data class Tile(val z: Int, val x: Int, val y: Int, val tmsY: Int)
        val tiles = ArrayList<Tile>()
        for (z in 5..maxZoom) {
            val n = 1 shl z
            val x0 = lonToTileX(west, z).coerceIn(0, n - 1)
            val x1 = lonToTileX(east, z).coerceIn(0, n - 1)
            val y0 = latToTileY(north, z).coerceIn(0, n - 1)
            val y1 = latToTileY(south, z).coerceIn(0, n - 1)
            for (x in x0..x1) for (y in y0..y1) {
                val tileLon = (x + 0.5) / n * 360.0 - 180.0
                val mercN = Math.PI - 2.0 * Math.PI * (y + 0.5) / n
                val tileLat = Math.toDegrees(atan(sinh(mercN)))
                val dy = (tileLat - latitude) * 111.32
                val dx = (tileLon - longitude) * 111.32 * cos(Math.toRadians(latitude))
                if (dx * dx + dy * dy <= (radiusKm + 12.0).pow(2)) {
                    tiles += Tile(z, x, y, n - 1 - y)
                }
            }
        }
        require(tiles.isNotEmpty()) { "No hay teselas para esa región." }
        require(tiles.size <= 6500) { "La selección supera 6.500 teselas. Reducí el radio o el nivel de detalle." }

        val folder = File(context.filesDir, "offline-maps").apply { mkdirs() }
        val target = File(folder, "carta_ign_${System.currentTimeMillis()}.mbtiles")
        val db = SQLiteDatabase.openOrCreateDatabase(target, null)
        try {
            db.execSQL("CREATE TABLE metadata (name TEXT PRIMARY KEY, value TEXT)")
            db.execSQL("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB, PRIMARY KEY (zoom_level, tile_column, tile_row))")
            db.execSQL("CREATE UNIQUE INDEX tile_index ON tiles (zoom_level, tile_column, tile_row)")
            val meta = mapOf(
                "name" to "IGN Argenmap Topográfico",
                "type" to "baselayer",
                "version" to "1",
                "description" to "Carta topográfica oficial IGN · uso offline · © Instituto Geográfico Nacional",
                "format" to "png",
                "bounds" to String.format(Locale.US, "%.6f,%.6f,%.6f,%.6f", west, south, east, north),
                "center" to String.format(Locale.US, "%.6f,%.6f,%d", longitude, latitude, maxZoom),
                "minzoom" to "5",
                "maxzoom" to maxZoom.toString()
            )
            db.beginTransaction()
            try {
                meta.forEach { (k, v) ->
                    db.execSQL("INSERT INTO metadata(name,value) VALUES(?,?)", arrayOf(k, v))
                }
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }

            db.beginTransaction()
            try {
                val insert = db.compileStatement("INSERT OR REPLACE INTO tiles(zoom_level,tile_column,tile_row,tile_data) VALUES(?,?,?,?)")
                tiles.forEachIndexed { index, tile ->
                    val bytes = fetchTile(tile.z, tile.x, tile.tmsY) ?: return@forEachIndexed
                    insert.clearBindings()
                    insert.bindLong(1, tile.z.toLong())
                    insert.bindLong(2, tile.x.toLong())
                    insert.bindLong(3, tile.tmsY.toLong())
                    insert.bindBlob(4, bytes)
                    insert.executeInsert()
                    if (index % 8 == 0 || index == tiles.lastIndex) progress(index + 1, tiles.size)
                }
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
            val count = db.rawQuery("SELECT COUNT(*) FROM tiles", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            check(count > 0) { "El IGN no entregó teselas para esta zona. Revisá la conexión o la cobertura." }
            db.execSQL("INSERT OR REPLACE INTO metadata(name,value) VALUES('attribution','© Instituto Geográfico Nacional (IGN), Argentina')")
        } catch (e: Exception) {
            db.close()
            target.delete()
            throw e
        }
        db.close()
        return target
    }

    private fun fetchTile(z: Int, x: Int, tmsY: Int): ByteArray? {
        val address = "$TILE_URL/$z/$x/$tmsY.png"
        var last: Exception? = null
        repeat(3) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(address).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 20000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "VIGIA-Android/1.0.5 (offline map download)")
                    setRequestProperty("Accept", "image/png")
                }
                val code = connection.responseCode
                if (code == 404 || code == 204) return null
                if (code !in 200..299) throw IllegalStateException("Servicio IGN respondió HTTP $code.")
                val bytes = connection.inputStream.use { it.readBytes() }
                if (bytes.isNotEmpty()) return bytes
                throw IllegalStateException("Tesela vacía.")
            } catch (e: Exception) {
                last = e
            } finally { connection?.disconnect() }
        }
        throw IllegalStateException("Falló la descarga de una tesela del IGN: ${last?.message ?: "sin respuesta"}.")
    }

    private fun lonToTileX(lon: Double, z: Int): Int =
        floor((lon + 180.0) / 360.0 * (1 shl z)).toInt()

    private fun latToTileY(lat: Double, z: Int): Int {
        val safe = lat.coerceIn(-85.0511, 85.0511)
        val rad = Math.toRadians(safe)
        return floor((1.0 - ln(tan(rad) + 1.0 / cos(rad)) / Math.PI) / 2.0 * (1 shl z)).toInt()
    }
}
