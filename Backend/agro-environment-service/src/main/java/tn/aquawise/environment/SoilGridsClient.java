package tn.aquawise.environment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Soil of one place from the SoilGrids 2.0 maps of ISRIC (CC BY 4.0), 5 to 15 cm deep, one value for 250 m x 250 m.
 * It asks the map server (WCS) for a small square around the plot. The simple REST interface of ISRIC is paused.
 */
@Component
class SoilGridsClient {
    /** Towns and lakes have no value on the map. The nearest soil is used, but not farther than this. */
    static final int MAX_DISTANCE_M = 5000;
    private static final double EARTH_RADIUS_M = 6378137;
    private static final String CRS = "http://www.opengis.net/def/crs/EPSG/0/152160"; // Homolosine, the grid of the maps
    private final RestClient http;
    private final String url;

    SoilGridsClient(@Value("${ms2.soil.url:https://maps.isric.org}") String url) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(2000);
        requestFactory.setReadTimeout(5000);
        this.http = RestClient.builder().requestFactory(requestFactory).build();
        this.url = url;
    }

    record Soil(BigDecimal pH, BigDecimal clayPercent, BigDecimal sandPercent, int distanceM) { }

    /** Empty when the map has no soil within 5 km. An exception means that the server did not answer correctly. */
    Optional<Soil> find(BigDecimal latitude, BigDecimal longitude) {
        double[] place = homolosine(latitude.doubleValue(), longitude.doubleValue());
        var maps = List.of("phh2o", "clay", "sand").stream()
                .map(name -> CompletableFuture.supplyAsync(() -> map(name, place))).toList();
        Grid pH = maps.get(0).join(), clay = maps.get(1).join(), sand = maps.get(2).join();
        if (clay.values.length != pH.values.length || sand.values.length != pH.values.length)
            throw new IllegalStateException("The soil maps do not have the same size");
        int nearest = -1;
        double distance = MAX_DISTANCE_M;
        for (int cell = 0; cell < pH.values.length; cell++) {
            double metres = Math.hypot(pH.x(cell) - place[0], pH.y(cell) - place[1]);
            // No data is 0 or negative. A place on the map has clay plus sand above 0.
            if (pH.values[cell] > 0 && clay.values[cell] + sand.values[cell] > 0 && metres <= distance) { nearest = cell; distance = metres; }
        }
        return nearest < 0 ? Optional.empty()
                : Optional.of(new Soil(tenth(pH.values[nearest]), tenth(clay.values[nearest]), tenth(sand.values[nearest]), (int) Math.round(distance)));
    }

    /** The maps store pH x 10, and clay and sand in g/kg: both are divided by 10. */
    private static BigDecimal tenth(short value) { return BigDecimal.valueOf(value, 1); }

    private Grid map(String name, double[] place) {
        String box = "&SUBSET=X(" + Math.round(place[0] - MAX_DISTANCE_M) + "," + Math.round(place[0] + MAX_DISTANCE_M)
                + ")&SUBSET=Y(" + Math.round(place[1] - MAX_DISTANCE_M) + "," + Math.round(place[1] + MAX_DISTANCE_M) + ")";
        byte[] image = http.get().uri(URI.create(url + "/mapserv?map=/map/" + name + ".map&SERVICE=WCS&VERSION=2.0.1&REQUEST=GetCoverage&COVERAGEID="
                + name + "_5-15cm_mean&FORMAT=GEOTIFF_INT16" + box + "&SUBSETTINGCRS=" + CRS + "&OUTPUTCRS=" + CRS)).retrieve().body(byte[].class);
        return read(image);
    }

    /** Goode Homolosine for Tunisia: a sinusoidal map around 30 degrees east. */
    static double[] homolosine(double latitude, double longitude) {
        if (latitude < 0 || latitude > 40 || longitude < -40 || longitude > 180)
            throw new IllegalArgumentException("Soil is available between 0 and 40 degrees north, east of 40 degrees west");
        double lat = Math.toRadians(latitude);
        return new double[] {EARTH_RADIUS_M * (Math.toRadians(30) + Math.toRadians(longitude - 30) * Math.cos(lat)), EARTH_RADIUS_M * lat};
    }

    /** Values row by row, with the corner (left, top) and the size of a cell in metres. */
    record Grid(int width, short[] values, double left, double top, double cellWidth, double cellHeight) {
        double x(int cell) { return left + (cell % width + 0.5) * cellWidth; }
        double y(int cell) { return top - (cell / width + 0.5) * cellHeight; }
    }

    /** Reads the small GeoTIFF of the server: 16-bit values, one block, compressed with zip or not. */
    static Grid read(byte[] image) {
        if (image == null || image.length < 8 || image[0] != 'I' || image[1] != 'I')
            throw new IllegalStateException("The soil map server did not send an image");
        try {
            var file = ByteBuffer.wrap(image).order(ByteOrder.LITTLE_ENDIAN);
            Map<Integer, Integer> tags = new HashMap<>();
            int directory = file.getInt(4);
            for (int entry = 0; entry < file.getShort(directory); entry++) {
                int at = directory + 2 + 12 * entry;
                tags.put(file.getShort(at) & 0xffff, file.getShort(at + 2) == 3 ? file.getShort(at + 8) & 0xffff : file.getInt(at + 8));
            }
            int width = tags.get(256), height = tags.get(257), compression = tags.getOrDefault(259, 1);
            boolean tiled = tags.containsKey(324);
            int blockWidth = tiled ? tags.get(322) : width, blockHeight = tiled ? tags.get(323) : tags.getOrDefault(278, height);
            int start = tags.get(tiled ? 324 : 273), length = tags.get(tiled ? 325 : 279);
            if (tags.get(258) != 16 || blockWidth < width || blockHeight < height || compression != 1 && compression != 8)
                throw new IllegalStateException("Unexpected soil image format");
            byte[] block = new byte[blockWidth * (tiled ? blockHeight : height) * 2];
            if (compression == 1) System.arraycopy(image, start, block, 0, Math.min(length, block.length));
            else {
                var zip = new Inflater();
                try { zip.setInput(image, start, length); if (zip.inflate(block) < block.length) throw new IllegalStateException("The soil image is cut"); }
                finally { zip.end(); }
            }
            var pixels = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            boolean differences = tags.getOrDefault(317, 1) == 2; // Each value is stored as a difference from its left neighbour
            short[] values = new short[width * height];
            for (int row = 0; row < height; row++) {
                short value = 0;
                for (int column = 0; column < width; column++) {
                    short pixel = pixels.get(row * blockWidth + column);
                    value = differences ? (short) (value + pixel) : pixel;
                    values[row * width + column] = value;
                }
            }
            int scale = tags.get(33550), corner = tags.get(33922);
            return new Grid(width, values, file.getDouble(corner + 24), file.getDouble(corner + 32), file.getDouble(scale), file.getDouble(scale + 8));
        } catch (DataFormatException | IndexOutOfBoundsException | NullPointerException error) {
            throw new IllegalStateException("The soil image cannot be read", error);
        }
    }
}
