package com.atakmap.android.plugintemplate.qc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Which button a report read back from a layer belongs to. Made-up project, several buttons per layer. */
public class ReportOwnerTest {

    private static final String SHARED = "https://services.example.invalid/Shared/FeatureServer/0";
    private static final String ALONE = "https://services.example.invalid/Alone/FeatureServer";

    private static JSONObject button(String id, String source, Object... fields) throws Exception {
        JSONArray infos = new JSONArray();
        for (int i = 0; i < fields.length; i += 2) {
            infos.put(new JSONObject().put("fieldName", fields[i]).put("value", fields[i + 1]));
        }
        return new JSONObject().put("templateId", id).put("dataSourceId", source).put("fieldInfos", infos);
    }

    private static QuickCaptureProject project(JSONObject... buttons) throws Exception {
        JSONArray templates = new JSONArray();
        for (JSONObject b : buttons) templates.put(b);
        return QuickCaptureProject.parse("made-up", "Test", new JSONObject()
                .put("dataSources", new JSONArray()
                        .put(new JSONObject().put("dataSourceId", "s").put("url", SHARED))
                        .put(new JSONObject().put("dataSourceId", "a").put("url", ALONE)))
                .put("templates", templates));
    }

    private static String owner(QuickCaptureProject p, String url, String attributes) throws Exception {
        QuickCaptureProject.Template t = p.templateFor(url, new JSONObject(attributes));
        return t == null ? null : t.id;
    }

    @Test public void buttonsOnOneLayerAreToldApartByTheirFixedValues() throws Exception {
        QuickCaptureProject p = project(
                button("tree", "s", "TYPE", "tree", "NOTE", "${userInput:note}"),
                button("fire", "s", "TYPE", "fire", "LEVEL", 1),
                button("bigfire", "s", "TYPE", "fire", "LEVEL", 2));
        assertEquals("tree", owner(p, SHARED, "{\"OBJECTID\":1,\"TYPE\":\"tree\",\"NOTE\":\"fire\"}"));
        assertEquals("fire", owner(p, SHARED, "{\"TYPE\":\"fire\",\"LEVEL\":1}"));
        assertEquals("number and field name as ArcGIS writes them", "bigfire",
                owner(p, SHARED + "/", "{\"type\":\"fire\",\"level\":2.0}"));
        assertNull("no button fills in this value", owner(p, SHARED, "{\"TYPE\":\"flood\"}"));
        assertNull(owner(p, SHARED, "{\"TYPE\":null}"));
    }

    @Test public void theButtonWithMoreMatchingValuesWins() throws Exception {
        QuickCaptureProject p = project(
                button("any", "s", "TYPE", "fire"),
                button("night", "s", "TYPE", "fire", "SHIFT", "night"));
        assertEquals("night", owner(p, SHARED, "{\"TYPE\":\"fire\",\"SHIFT\":\"night\"}"));
        assertEquals("any", owner(p, SHARED, "{\"TYPE\":\"fire\",\"SHIFT\":\"day\"}"));
    }

    @Test public void aTieGivesNoName() throws Exception {
        QuickCaptureProject p = project(
                button("one", "s", "NOTE", "${userInput:a}"),
                button("two", "s", "NOTE", "${userInput:b}"));
        assertNull(owner(p, SHARED, "{\"NOTE\":\"x\"}"));
    }

    @Test public void theOnlyButtonOfALayerOwnsItsReports() throws Exception {
        QuickCaptureProject p = project(
                button("tree", "s", "TYPE", "tree"),
                button("water", "a", "TYPE", "water"));
        assertEquals("an address without the layer number", "water",
                owner(p, ALONE + "/0", "{\"TYPE\":\"edited in ArcGIS\"}"));
    }
}
