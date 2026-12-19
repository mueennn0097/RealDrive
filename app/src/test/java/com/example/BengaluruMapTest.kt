package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.map.BengaluruGeoProjection
import com.example.map.BengaluruLandmark
import com.example.map.BengaluruMapData
import com.example.map.BengaluruMapRenderer
import com.example.map.BengaluruMapRepository
import com.example.map.OsmGraphEdge
import com.example.map.OsmRoad
import com.example.map.OsmRoadClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BengaluruMapTest {

    @Test
    fun `projection round-trips world and geographic coordinates anchored at MG Road`() {
        val geo = BengaluruGeoProjection.worldToGeo(0f, 28f)
        assertEquals(12.975588, geo.lat, 0.0001)
        assertEquals(77.605850, geo.lon, 0.0001)

        val (rx, rz) = BengaluruGeoProjection.geoToWorld(geo.lat, geo.lon)
        assertTrue("Round-trip X error too large: $rx", hypot(rx - 0f, rz - 28f) < 0.05f)

        val farGeo = BengaluruGeoProjection.worldToGeo(-1850f, 1420f)
        val (fx, fz) = BengaluruGeoProjection.geoToWorld(farGeo.lat, farGeo.lon)
        assertTrue("Far round-trip error too large", hypot(fx - (-1850f), fz - 1420f) < 0.1f)
    }

    @Test
    fun `synthetic road graph routing respects one-way street direction`() {
        // Graph layout:
        // 0 --(oneway forward)--> 1 (short 100m), 1 --(two-way)--> 2 (100m)
        // Going 0 -> 1 is direct 100m. Going 1 -> 0 cannot traverse 0->1 backwards, so it takes 1 -> 2 -> 0 (450m).
        val nodes = floatArrayOf(
            0f, 0f,
            100f, 0f,
            100f, 200f
        )
        val adj: Array<List<OsmGraphEdge>> = arrayOf(
            listOf(OsmGraphEdge(1, 100f, 'p'), OsmGraphEdge(2, 223.6f, 's')),
            listOf(OsmGraphEdge(2, 200f, 's')),
            listOf(OsmGraphEdge(0, 223.6f, 's'), OsmGraphEdge(1, 200f, 's'))
        )
        val revAdj: Array<List<OsmGraphEdge>> = arrayOf(
            emptyList(),
            listOf(OsmGraphEdge(0, 100f, 'p')),
            emptyList()
        )
        val data = BengaluruMapData(
            attribution = "© OpenStreetMap contributors",
            originLat = BengaluruGeoProjection.DEFAULT_ORIGIN_LAT,
            originLon = BengaluruGeoProjection.DEFAULT_ORIGIN_LON,
            minX = -200f,
            maxX = 300f,
            minZ = -200f,
            maxZ = 300f,
            roads = listOf(OsmRoad(OsmRoadClass.PRIMARY, 10f, "OneWay Ave", 1, floatArrayOf(0f, 0f, 100f, 0f))),
            parks = emptyList(),
            waters = emptyList(),
            waterways = emptyList(),
            rails = emptyList(),
            buildings = listOf<FloatArray>(),
            landmarks = listOf<BengaluruLandmark>(),
            graphNodes = nodes,
            graphAdjacency = adj,
            reverseAdjacency = revAdj
        )

        val forward = BengaluruGeoProjection.calculateOsmRoute(data, 0f, 0f, 100f, 0f, "End")
        assertTrue("Forward route should take short 100m leg", forward.totalDistanceMeters < 110f)

        val reverse = BengaluruGeoProjection.calculateOsmRoute(data, 100f, 0f, 0f, 0f, "Start")
        assertTrue("Reverse route must detour via node 2 instead of going wrong way up oneway street", reverse.totalDistanceMeters > 350f)
        assertTrue("Reverse route should include node 2", reverse.nodeIds.contains("osm_2"))
    }

    @Test
    fun `bundled bengaluru OSM dataset parses routes to landmarks and renders cached bitmap`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val json = context.assets.open("bengaluru-map.json").bufferedReader().use { it.readText() }
        val data = BengaluruMapRepository.parseMapJson(json)

        assertTrue("Expected > 5,000 roads", data.roads.size > 5000)
        assertTrue("Expected > 200 parks", data.parks.size > 200)
        assertTrue("Expected water polygons", data.waters.isNotEmpty())
        assertTrue("Expected > 1,000 buildings", data.buildings.size > 1000)
        assertTrue("Expected > 100 landmarks", data.landmarks.size > 100)
        assertTrue("Expected > 5,000 graph nodes", data.nodeCount > 5000)

        val streetAtSpawn = BengaluruGeoProjection.findNearestStreetName(data, 0f, 28f)
        assertEquals("Mahatma Gandhi Road", streetAtSpawn)

        val cubbon = data.landmarks.first { it.name.contains("Cubbon Park", ignoreCase = true) }
        val route = BengaluruGeoProjection.calculateOsmRoute(data, 0f, 28f, cubbon.x, cubbon.z, cubbon.name)
        assertTrue("Expected multi-segment route to Cubbon Park", route.waypoints.size >= 4)
        assertTrue("Expected realistic route distance > 300m", route.totalDistanceMeters > 300f)

        val layer = BengaluruMapRenderer.buildBaseLayer(data)
        assertTrue(layer.bitmap.width > 1000 && layer.bitmap.height > 1000)
        assertEquals(Bitmap.Config.RGB_565, layer.bitmap.config)
    }
}
