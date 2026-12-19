package com.example.map

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

object BengaluruMapRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadStarted = AtomicBoolean(false)

    private val _mapState = MutableStateFlow<BengaluruMapLoadState>(BengaluruMapLoadState.Loading)
    val mapState: StateFlow<BengaluruMapLoadState> = _mapState.asStateFlow()

    private val _baseLayer = MutableStateFlow<BengaluruBaseLayer?>(null)
    val baseLayer: StateFlow<BengaluruBaseLayer?> = _baseLayer.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (_mapState.value is BengaluruMapLoadState.Ready && _baseLayer.value != null) return
        if (!loadStarted.compareAndSet(false, true)) return

        val appCtx = context.applicationContext
        scope.launch {
            try {
                val jsonText = appCtx.assets.open("bengaluru-map.json").bufferedReader().use { it.readText() }
                val parsed = parseMapJson(jsonText)
                _mapState.value = BengaluruMapLoadState.Ready(parsed)
                val layer = BengaluruMapRenderer.buildBaseLayer(parsed)
                _baseLayer.value = layer
            } catch (t: Throwable) {
                _mapState.value = BengaluruMapLoadState.Error(t.message ?: "Unable to load Bengaluru map")
            }
        }
    }

    fun parseMapJson(jsonText: String): BengaluruMapData {
        val root = JSONObject(jsonText)
        val attribution = root.optString("attribution", "© OpenStreetMap contributors")
        val originLat = root.optDouble("originLat", BengaluruGeoProjection.DEFAULT_ORIGIN_LAT)
        val originLon = root.optDouble("originLon", BengaluruGeoProjection.DEFAULT_ORIGIN_LON)
        val bounds = root.optJSONObject("bounds")
        val minX = bounds?.optDouble("minX", -4000.0)?.toFloat() ?: -4000f
        val maxX = bounds?.optDouble("maxX", 3600.0)?.toFloat() ?: 3600f
        val minZ = bounds?.optDouble("minZ", -3600.0)?.toFloat() ?: -3600f
        val maxZ = bounds?.optDouble("maxZ", 3400.0)?.toFloat() ?: 3400f

        val roadsArr = root.optJSONArray("roads") ?: JSONArray()
        val roads = ArrayList<OsmRoad>(roadsArr.length())
        for (i in 0 until roadsArr.length()) {
            val obj = roadsArr.getJSONObject(i)
            val clsStr = obj.optString("c", "u")
            val cls = OsmRoadClass.fromCode(clsStr.firstOrNull() ?: 'u')
            val widthM = obj.optDouble("w", 6.5).toFloat()
            val name = obj.optString("n", "")
            val oneway = obj.optInt("ow", 0)
            val pts = jsonToFloatArray(obj.getJSONArray("p"))
            if (pts.size >= 4) {
                roads.add(OsmRoad(cls, widthM, name, oneway, pts))
            }
        }
        roads.sortBy { it.roadClass.zOrder }

        val parksArr = root.optJSONArray("parks") ?: JSONArray()
        val parks = ArrayList<OsmPolygon>(parksArr.length())
        for (i in 0 until parksArr.length()) {
            val obj = parksArr.getJSONObject(i)
            val pts = jsonToFloatArray(obj.getJSONArray("p"))
            if (pts.size >= 6) parks.add(OsmPolygon(obj.optString("n", ""), pts))
        }

        val watersArr = root.optJSONArray("waters") ?: JSONArray()
        val waters = ArrayList<OsmPolygon>(watersArr.length())
        for (i in 0 until watersArr.length()) {
            val obj = watersArr.getJSONObject(i)
            val pts = jsonToFloatArray(obj.getJSONArray("p"))
            if (pts.size >= 6) waters.add(OsmPolygon(obj.optString("n", ""), pts))
        }

        val waterwaysArr = root.optJSONArray("waterways") ?: JSONArray()
        val waterways = ArrayList<FloatArray>(waterwaysArr.length())
        for (i in 0 until waterwaysArr.length()) {
            val obj = waterwaysArr.getJSONObject(i)
            val pts = jsonToFloatArray(obj.getJSONArray("p"))
            if (pts.size >= 4) waterways.add(pts)
        }

        val railsArr = root.optJSONArray("rails") ?: JSONArray()
        val rails = ArrayList<OsmRail>(railsArr.length())
        for (i in 0 until railsArr.length()) {
            val obj = railsArr.getJSONObject(i)
            val pts = jsonToFloatArray(obj.getJSONArray("p"))
            if (pts.size >= 4) {
                rails.add(OsmRail(obj.optString("t", "rail"), obj.optString("n", ""), pts))
            }
        }

        val bldgArr = root.optJSONArray("buildings") ?: JSONArray()
        val buildings = ArrayList<FloatArray>(bldgArr.length())
        for (i in 0 until bldgArr.length()) {
            val pts = jsonToFloatArray(bldgArr.getJSONArray(i))
            if (pts.size >= 6) buildings.add(pts)
        }

        val lmArr = root.optJSONArray("landmarks") ?: JSONArray()
        val landmarks = ArrayList<BengaluruLandmark>(lmArr.length())
        for (i in 0 until lmArr.length()) {
            val obj = lmArr.getJSONObject(i)
            landmarks.add(
                BengaluruLandmark(
                    name = obj.optString("n"),
                    category = obj.optString("c", "poi"),
                    x = obj.optDouble("x").toFloat(),
                    z = obj.optDouble("z").toFloat(),
                    lat = obj.optDouble("lat"),
                    lon = obj.optDouble("lon")
                )
            )
        }

        val graphObj = root.optJSONObject("graph")
        val nodesArr = graphObj?.optJSONArray("nodes") ?: JSONArray()
        val graphNodes = jsonToFloatArray(nodesArr)
        val nodeCount = graphNodes.size / 2

        val adj = Array(nodeCount) { ArrayList<OsmGraphEdge>(4) }
        val revAdj = Array(nodeCount) { ArrayList<OsmGraphEdge>(4) }
        val edgesArr = graphObj?.optJSONArray("edges") ?: JSONArray()
        for (i in 0 until edgesArr.length()) {
            val e = edgesArr.getJSONArray(i)
            val u = e.getInt(0)
            val v = e.getInt(1)
            val dist = e.getDouble(2).toFloat()
            val ow = e.getInt(3)
            val cls = e.optString(4, "u").firstOrNull() ?: 'u'
            if (u in 0 until nodeCount && v in 0 until nodeCount) {
                adj[u].add(OsmGraphEdge(v, dist, cls))
                if (ow == 0) {
                    adj[v].add(OsmGraphEdge(u, dist, cls))
                } else {
                    revAdj[v].add(OsmGraphEdge(u, dist, cls))
                }
            }
        }

        @Suppress("UNCHECKED_CAST")
        return BengaluruMapData(
            attribution = attribution,
            originLat = originLat,
            originLon = originLon,
            minX = minX,
            maxX = maxX,
            minZ = minZ,
            maxZ = maxZ,
            roads = roads,
            parks = parks,
            waters = waters,
            waterways = waterways,
            rails = rails,
            buildings = buildings,
            landmarks = landmarks,
            graphNodes = graphNodes,
            graphAdjacency = adj as Array<List<OsmGraphEdge>>,
            reverseAdjacency = revAdj as Array<List<OsmGraphEdge>>
        )
    }

    private fun jsonToFloatArray(arr: JSONArray): FloatArray {
        val out = FloatArray(arr.length())
        for (i in 0 until arr.length()) {
            out[i] = arr.getDouble(i).toFloat()
        }
        return out
    }
}
