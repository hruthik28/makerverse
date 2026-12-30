import com.makerverse.paper.PaperDesignDerivation;
import com.makerverse.paper.PaperSolidGenerator;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Generates the read-only browser preview from the existing Paper domain derivation. */
public class GeneratePaperPreview {
    static BigDecimal mm(String value) { return new BigDecimal(value); }
    static String json(Object value) throws ReflectiveOperationException {
        if (value == null) return "null";
        if (value instanceof String s) return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        if (value instanceof Enum<?> e) return json(e.name());
        if (value instanceof Map<?, ?> m) {
            var fields = new java.util.ArrayList<String>();
            for (var entry : m.entrySet()) fields.add(json(entry.getKey().toString()) + ":" + json(entry.getValue()));
            return "{" + String.join(",", fields) + "}";
        }
        if (value instanceof Iterable<?> list) {
            var items = new java.util.ArrayList<String>();
            for (var item : list) items.add(json(item));
            return "[" + String.join(",", items) + "]";
        }
        if (value.getClass().isRecord()) {
            var fields = new LinkedHashMap<String, Object>();
            for (var component : value.getClass().getRecordComponents())
                fields.put(component.getName(), component.getAccessor().invoke(value));
            return json(fields);
        }
        throw new IllegalArgumentException("Unsupported preview value");
    }
    public static void main(String[] args) throws Exception {
        var models = new LinkedHashMap<String, PaperSolidGenerator.Model>();
        models.put("CUBE", new PaperSolidGenerator.Cube(mm("25")));
        models.put("CUBOID", new PaperSolidGenerator.Cuboid(mm("30"), mm("20"), mm("40")));
        models.put("TRIANGULAR_PRISM", new PaperSolidGenerator.TriangularPrism(mm("25"), mm("25"), mm("25"), mm("35")));
        models.put("SQUARE_PYRAMID", new PaperSolidGenerator.SquarePyramid(mm("30"), mm("35")));
        var previews = new LinkedHashMap<String, Object>();
        for (var entry : models.entrySet()) {
            var design = PaperDesignDerivation.derive(entry.getValue());
            var projection = new LinkedHashMap<String, Object>();
            projection.put("solid", design.solid());
            projection.put("net", design.net());
            projection.put("markings", design.markings());
            projection.put("instructions", design.instructions());
            previews.put(entry.getKey(), projection);
        }
        Files.writeString(Path.of(args[0]), json(previews) + System.lineSeparator());
    }
}
