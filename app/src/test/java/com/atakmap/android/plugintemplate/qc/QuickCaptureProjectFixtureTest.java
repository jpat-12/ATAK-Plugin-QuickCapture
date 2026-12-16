package com.atakmap.android.plugintemplate.qc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * {@link QuickCaptureProject#parse} over the synthetic project files in
 * {@code src/test/resources/qc/}: the three wrappers (project / application / bare),
 * grouped and ungrouped templates, user inputs, reference links and malformed entries.
 */
public class QuickCaptureProjectFixtureTest {

    private static JSONObject fixture(String name) throws Exception {
        try (InputStream in = QuickCaptureProjectFixtureTest.class.getResourceAsStream("/qc/" + name)) {
            if (in == null) throw new AssertionError("missing fixture " + name);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    private static QuickCaptureProject parse(String name) throws Exception {
        return QuickCaptureProject.parse("https://share.example.invalid/" + name, "Test project", fixture(name));
    }

    private static QuickCaptureProject.Template template(QuickCaptureProject p, String id) {
        for (QuickCaptureProject.Template t : p.templates) if (id.equals(t.id)) return t;
        throw new AssertionError("no template " + id);
    }

    private static List<String> ids(List<QuickCaptureProject.UserInput> inputs) {
        List<String> out = new ArrayList<>();
        for (QuickCaptureProject.UserInput i : inputs) out.add(i.id);
        return out;
    }

    // ── grouped-project.json ─────────────────────────────────────────────────

    @Test public void projectWrapperDataSourcesAndOrder() throws Exception {
        QuickCaptureProject p = parse("grouped-project.json");
        assertEquals("0000aaaa1111bbbb2222cccc3333dddd", p.itemId);
        assertEquals("Test project", p.title);
        assertEquals(Arrays.asList("0", "1"), new ArrayList<>(p.dataSources.keySet()));
        List<String> order = new ArrayList<>();
        for (QuickCaptureProject.Template t : p.templates) order.add(t.id);
        // Group-embedded templates first, then the top-level list.
        assertEquals(Arrays.asList("downed-tree", "hazard-guide", "water-point", "ungrouped"), order);
    }

    @Test public void groupsAssignedByEmbeddingOrById() throws Exception {
        QuickCaptureProject p = parse("grouped-project.json");
        assertEquals("Hazards", template(p, "downed-tree").group);
        assertEquals("Hazards", template(p, "hazard-guide").group);
        assertEquals("Assets", template(p, "water-point").group);
        assertNull(template(p, "ungrouped").group);
        assertEquals(3, p.columnsFor("Hazards"));
        assertEquals(2, p.columnsFor("Assets"));      // no "columns": default
        assertEquals(2, p.columnsFor("Unknown"));
    }

    @Test public void captureCardDetails() throws Exception {
        QuickCaptureProject p = parse("grouped-project.json");
        QuickCaptureProject.Template t = template(p, "downed-tree");
        assertEquals("Downed tree", t.label);
        assertEquals("#AA3300", t.color);
        assertEquals("tree.png", t.image);
        assertEquals("button", t.type);
        assertTrue(t.photoRequired);
        assertTrue(p.hasCaptureTarget(t));
        assertFalse(p.isReferenceLink(t));
        assertEquals("https://services.example.invalid/arcgis/rest/services/Hazards/FeatureServer/0", p.urlFor(t));
        // Non-object fieldInfos entries are skipped; a null value is kept as a field.
        assertEquals(Arrays.asList("TYPE", "CREW", "COUNT", "COUNT_AGAIN", "REPORTER", "HEADING", "NOTE"),
                new ArrayList<>(t.fields.keySet()));
        // Each referenced input once, in first-use order.
        assertEquals(Arrays.asList("crew", "count"), t.inputIds);
    }

    @Test public void referenceLinkCard() throws Exception {
        QuickCaptureProject p = parse("grouped-project.json");
        QuickCaptureProject.Template t = template(p, "hazard-guide");
        assertFalse(p.hasCaptureTarget(t));
        assertTrue(p.isReferenceLink(t));
        assertEquals("https://help.example.invalid/hazards", t.url);
        try {
            p.urlFor(t);
            fail("a reference link has no Feature Service to submit to");
        } catch (Exception expected) { /* ok */ }
    }

    @Test public void topLevelTemplatesUseIdAndDefaults() throws Exception {
        QuickCaptureProject p = parse("grouped-project.json");
        QuickCaptureProject.Template w = template(p, "water-point");
        assertEquals("Water point", w.label);
        assertEquals("#315D84", w.color);           // default colour
        assertFalse(w.photoRequired);
        assertEquals(12.5, ((Number) w.fields.get("FLOW")).doubleValue(), 0);
        assertEquals(Arrays.asList("depth"), w.inputIds);
        QuickCaptureProject.Template u = template(p, "ungrouped");
        assertEquals("ungrouped", u.label);         // no displayInfo: label falls back to id
        assertNull(u.image);
    }

    @Test public void userInputsProjectVersusPerCard() throws Exception {
        QuickCaptureProject p = parse("grouped-project.json");
        assertEquals(Arrays.asList("crew"), ids(p.projectInputs()));
        // "crew" is project-wide, so it is not asked again per card.
        assertEquals(Arrays.asList("count"), ids(p.inputsFor(template(p, "downed-tree"))));
        assertEquals(Arrays.asList("depth"), ids(p.inputsFor(template(p, "water-point"))));

        QuickCaptureProject.UserInput crew = p.userInputs.get("crew");
        assertTrue(crew.required);
        assertFalse(crew.numeric);
        assertEquals("Crew name", crew.label);

        QuickCaptureProject.UserInput count = p.userInputs.get("count");
        assertTrue(count.numeric);
        assertEquals("button", count.mode);
        assertEquals(2, count.choices.size());       // the non-object coded value is skipped
        assertEquals("Two", count.choices.get(1).name);
        assertEquals(2, ((Number) count.choices.get(1).code).intValue());

        QuickCaptureProject.UserInput depth = p.userInputs.get("depth");
        assertTrue(depth.numeric);
        assertEquals("depth", depth.label);          // no label: falls back to id
        assertTrue(depth.choices.isEmpty());
    }

    // ── other wrappers ───────────────────────────────────────────────────────

    @Test public void applicationWrapper() throws Exception {
        QuickCaptureProject p = parse("application-wrapped.json");
        assertEquals("4444eeee5555ffff6666aaaa7777bbbb", p.itemId);
        // A data source without an id is keyed by its position.
        assertEquals(Arrays.asList("0"), new ArrayList<>(p.dataSources.keySet()));
        assertEquals(1, p.columnsFor("Road damage"));   // columns 0 is clamped to 1
        QuickCaptureProject.Template pothole = template(p, "pothole");
        assertEquals("0", pothole.dataSourceId);        // no captureInfo: data source "0"
        assertTrue(p.hasCaptureTarget(pothole));
        assertEquals("washout", template(p, "washout").label);
    }

    @Test public void singleFeatureLayerGetsADefaultCard() throws Exception {
        QuickCaptureProject p = parse("single-layer.json");
        assertEquals(1, p.templates.size());
        QuickCaptureProject.Template t = p.templates.get(0);
        assertEquals("default", t.id);
        assertEquals("Test project", t.label);
        assertEquals("survey", t.dataSourceId);
        assertTrue(p.hasCaptureTarget(t));
        assertEquals("", p.itemId);
    }

    @Test public void noTemplatesAndSeveralSourcesIsRejected() throws Exception {
        try {
            parse("no-templates-two-sources.json");
            fail("expected an error");
        } catch (Exception e) {
            assertEquals("Project contains no supported capture templates", e.getMessage());
        }
    }

    @Test public void linksOnlyProjectParses() throws Exception {
        QuickCaptureProject p = parse("links-only.json");
        assertTrue(p.dataSources.isEmpty());
        QuickCaptureProject.Template sop = template(p, "sop");
        assertEquals("link", sop.type);
        assertTrue(p.isReferenceLink(sop));
        QuickCaptureProject.Template blank = template(p, "blank-link");
        assertFalse(p.isReferenceLink(blank));        // an empty URL is not a link
        assertFalse(p.hasCaptureTarget(blank));
    }

    @Test public void featureLayerUrlShapeUsedByTheClient() throws Exception {
        // ArcGisQuickCaptureClient builds this root for a pasted FeatureServer URL.
        JSONObject root = new JSONObject("{\"dataSources\":[{\"dataSourceId\":\"0\","
                + "\"url\":\"https://services.example.invalid/arcgis/rest/services/X/FeatureServer/0\"}]}");
        QuickCaptureProject p = QuickCaptureProject.parse("pasted", "Feature Layer Capture", root);
        assertEquals("Feature Layer Capture", p.templates.get(0).label);
        assertEquals("0", p.templates.get(0).dataSourceId);
    }

    // ── attribute resolution (needs the SDK's GeoPoint type to load) ─────────

    @Test public void resolveAttributesFillsInputsAndDropsUnresolved() throws Exception {
        // Through reflection so this file compiles and runs without the SDK; skipped without it.
        Class<?> geo;
        Object point;
        try {
            geo = Class.forName("com.atakmap.coremap.maps.coords.GeoPoint");
            point = geo.getConstructor(double.class, double.class).newInstance(10.0, 20.0);
        } catch (Throwable t) {
            geo = null;
            point = null;
        }
        assumeTrue("ATAK SDK GeoPoint not usable on the test classpath", point != null);

        QuickCaptureProject p = parse("grouped-project.json");
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("crew", "Team 4");
        inputs.put("count", 2);
        JSONObject a = (JSONObject) QuickCaptureProject.class
                .getMethod("resolveAttributes", QuickCaptureProject.Template.class, Map.class, String.class, geo)
                .invoke(p, template(p, "downed-tree"), inputs, "UNIT-7", point);
        assertEquals("tree", a.get("TYPE"));
        assertEquals("Team 4", a.get("CREW"));
        assertEquals(2, a.get("COUNT"));
        assertEquals("UNIT-7", a.get("REPORTER"));
        assertFalse(a.has("HEADING"));   // unresolved sensor variable: not sent
        assertFalse(a.has("NOTE"));      // null value: not sent
    }
}
