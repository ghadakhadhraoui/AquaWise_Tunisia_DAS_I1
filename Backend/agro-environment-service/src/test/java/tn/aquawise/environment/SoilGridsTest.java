package tn.aquawise.environment;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.DeflaterOutputStream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Reads an image with the format and values of ISRIC, then follows the rules with a fake map server. */
class SoilGridsTest {
    /** pH x 10 around Sfax (34.8, 10.6), 3 x 3 cells, from maps.isric.org on 27 December 2026 (same header and values, zipped again). */
    private static final String SFAX = "SUkqAAgAAAAVAAABAwABAAAAAwAAAAEBAwABAAAAAwAAAAIBAwABAAAAEAAAAAMBAwABAAAACAAAAAYBAwABAAAAAQAAABUBAwABAAAAAQAAABoBBQABAAAACgEAABsBBQABAAAAEgEAABwBAwABAAAAAQAAACgBAwABAAAAAgAAAD0BAwABAAAAAgAAAEIBAwABAAAAAAEAAEMBAwABAAAAAAEAAEQBBAABAAAAkAMAAEUBBAABAAAAoQAAAFMBAwABAAAAAgAAAA6DDAADAAAAGgEAAIKEDAAGAAAAMgEAAK+HAwA4AAAAYgEAALCHDAAGAAAA0gEAALGHAgCOAQAAAgIAAAAAAABIAAAAAQAAAEgAAAABAAAAALCqqqqqcEAAoKqqqqpwQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAIjkN0EAAAAAB49NQQAAAAAAAAAAAQABAAAADQAABAAAAQD/fwEEAAABAAEAAgSxhwgAAAAACAAAAQD/fwEIsYcnAAgAAggAAAEAthgGCAAAAQCOIwkIsIcBAAEACwiwhwEAAAANCLCHAQACAA4IsIcDAAMAAQyxh14BLwAEDAAAAQApI4htdJYdpHJAAAAAQKZUWEEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAHVua25vd258R0NTIE5hbWUgPSB1bmtub3dufFByaW1lbSA9IEdyZWVud2ljaHx8RVNSSSBQRSBTdHJpbmcgPSBQUk9KQ1NbInVua25vd24iLEdFT0dDU1siR0NTX3Vua25vd24iLERBVFVNWyJEX1dHU18xOTg0IixTUEhFUk9JRFsiV0dTXzE5ODQiLDYzNzgxMzcuMCwyOTguMjU3MjIzNTYzXV0sUFJJTUVNWyJHcmVlbndpY2giLDAuMF0sVU5JVFsiRGVncmVlIiwwLjAxNzQ1MzI5MjUxOTk0MzNdXSxQUk9KRUNUSU9OWyJHb29kZV9Ib21vbG9zaW5lIl0sUEFSQU1FVEVSWyJGYWxzZV9FYXN0aW5nIiwwLjBdLFBBUkFNRVRFUlsiRmFsc2VfTm9ydGhpbmciLDAuMF0sUEFSQU1FVEVSWyJDZW50cmFsX01lcmlkaWFuIiwwLjBdLFBBUkFNRVRFUlsiT3B0aW9uIiwxLjBdLFVOSVRbIk1ldGVyIiwxLjBdXXwAeNrt0TEBAAAIwzCQiH8x48UDiYR2is9Gguf/k5YBAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA4FnDlAvM=";
    private static final BigDecimal LAT = new BigDecimal("35.678"), LON = new BigDecimal("10.096");
    private static HttpServer server;
    private static final Map<String, byte[]> ANSWERS = new HashMap<>();
    private static final AtomicInteger CALLS = new AtomicInteger();

    @BeforeAll
    static void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/mapserv", exchange -> {
            CALLS.incrementAndGet();
            String name = exchange.getRequestURI().getQuery().replaceAll(".*COVERAGEID=(\\w+?)_.*", "$1");
            byte[] body = ANSWERS.getOrDefault(name, "<xml>error</xml>".getBytes());
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }
    @AfterAll static void stop() { server.stop(0); }
    @BeforeEach void clear() { ANSWERS.clear(); CALLS.set(0); }

    private static SoilGridsClient client() { return new SoilGridsClient("http://127.0.0.1:" + server.getAddress().getPort()); }

    /** One row of three cells of 1000 m. The plot is in the first one. */
    private static byte[] map(int... values) throws Exception {
        double[] place = SoilGridsClient.homolosine(LAT.doubleValue(), LON.doubleValue());
        var pixels = ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN);
        int left = 0;
        for (int value : values) { pixels.putShort((short) (value - left)); left = value; }
        var zipped = new ByteArrayOutputStream();
        try (var zip = new DeflaterOutputStream(zipped)) { zip.write(pixels.array()); }
        int[][] tags = {{256, 3}, {257, 1}, {258, 16}, {259, 8}, {273, 0}, {279, zipped.size()}, {317, 2}, {33550, 0}, {33922, 0}};
        int extra = 8 + 2 + tags.length * 12 + 4;
        tags[4][1] = extra + 72; tags[7][1] = extra; tags[8][1] = extra + 24;
        var file = ByteBuffer.allocate(extra + 72 + zipped.size()).order(ByteOrder.LITTLE_ENDIAN);
        file.put((byte) 'I').put((byte) 'I').putShort((short) 42).putInt(8).putShort((short) tags.length);
        for (int[] tag : tags) file.putShort((short) tag[0]).putShort((short) 4).putInt(1).putInt(tag[1]);
        file.putInt(0).putDouble(1000).putDouble(1000).putDouble(0);
        file.putDouble(0).putDouble(0).putDouble(0).putDouble(place[0] - 500).putDouble(place[1] + 500).putDouble(0);
        return file.put(zipped.toByteArray()).array();
    }

    @Test
    void readsTheImageFormatOfIsric() {
        var grid = SoilGridsClient.read(Base64.getDecoder().decode(SFAX));
        assertThat(grid.values()).containsExactly((short) 81, (short) 81, (short) 81, (short) 81, (short) 81, (short) 81, (short) 81, (short) 80, (short) 81);
        double[] sfax = SoilGridsClient.homolosine(34.8, 10.6);
        assertThat(Math.hypot(grid.x(4) - sfax[0], grid.y(4) - sfax[1])).isLessThan(250);
    }

    @Test
    void aTownWithoutValueTakesTheNearestSoil() throws Exception {
        ANSWERS.putAll(Map.of("phh2o", map(0, 79, 84), "clay", map(0, 335, 100), "sand", map(0, 325, 700)));
        var soil = client().find(LAT, LON).orElseThrow();
        assertThat(soil.pH()).isEqualByComparingTo("7.9");
        assertThat(soil.clayPercent()).isEqualByComparingTo("33.5");
        assertThat(soil.distanceM()).isEqualTo(1000);
        ANSWERS.put("phh2o", map(0, 0, 0));
        assertThat(client().find(LAT, LON)).isEmpty();
    }

    @Test
    void theSoilIsAskedOnceAndLabelledAsAnEstimate() throws Exception {
        ANSWERS.putAll(Map.of("phh2o", map(0, 79, 84), "clay", map(0, 335, 100), "sand", map(0, 325, 700)));
        var rows = mock(SoilEstimateRepository.class);
        var saved = new SoilEstimate[1];
        when(rows.save(any())).thenAnswer(call -> saved[0] = call.getArgument(0));
        when(rows.findByLatitudeAndLongitude(any(), any())).thenAnswer(call -> Optional.ofNullable(saved[0]));
        var service = new SoilService(rows, client(), false);
        for (int i = 0; i < 2; i++) {
            var soil = service.find(UUID.randomUUID(), LAT, LON);
            assertThat(soil.pH()).isEqualByComparingTo("7.9");
            assertThat(soil.texture()).isEqualTo("MEDIUM");
            assertThat(soil.dataKind()).isEqualTo("ESTIMATED");
            assertThat(soil.source()).contains("SoilGrids", "1.0 km from the plot");
        }
        assertThat(CALLS.get()).isEqualTo(3);
    }

    @Test
    void aStoppedServerGivesUnknownAndIsNotAskedAtEveryPage() {
        var rows = mock(SoilEstimateRepository.class);
        when(rows.findByLatitudeAndLongitude(any(), any())).thenReturn(Optional.empty());
        var service = new SoilService(rows, client(), false); // The server answers with an XML error
        for (int i = 0; i < 2; i++) {
            var soil = service.find(UUID.randomUUID(), LAT, LON);
            assertThat(soil.pH()).isNull();
            assertThat(soil.dataKind()).isEqualTo("UNKNOWN");
        }
        assertThat(CALLS.get()).isLessThanOrEqualTo(3); // The first error can arrive before the other two calls
        verify(rows, never()).save(any());
    }

    @Test
    void theTextureFollowsTheThreeFaoClasses() {
        assertThat(SoilService.texture(new BigDecimal("38.5"), new BigDecimal("25.9"))).isEqualTo("HEAVY");
        assertThat(SoilService.texture(new BigDecimal("12.8"), new BigDecimal("66.8"))).isEqualTo("LIGHT");
        assertThat(SoilService.texture(new BigDecimal("22.7"), new BigDecimal("49.7"))).isEqualTo("MEDIUM");
    }
}
