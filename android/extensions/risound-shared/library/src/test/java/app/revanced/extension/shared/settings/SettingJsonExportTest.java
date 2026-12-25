package app.revanced.extension.shared.settings;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Removing the outer braces of an export keeps every key and value. */
public class SettingJsonExportTest {

    @Test
    public void compactJsonKeepsEveryKeyAndValue() {
        assertEquals("\"first\":1,\"second\":\"two\"",
                Setting.JsonExport.removeOuterBraces("{\"first\":1,\"second\":\"two\"}"));
    }

    @Test
    public void prettyJsonIsTrimmedInsideTheBraces() {
        String json = "{\n  \"first\": 1,\n  \"second\": \"two\"\n}";
        assertEquals("\"first\": 1,\n  \"second\": \"two\"",
                Setting.JsonExport.removeOuterBraces(json));
    }

    @Test
    public void whitespaceDirectlyInsideTheBracesIsTrimmed() {
        assertEquals("\"first\": 1",
                Setting.JsonExport.removeOuterBraces("  {  \"first\": 1  }  "));
    }

    @Test
    public void nestedBracesOfValuesAreKept() {
        assertEquals("\"outer\":{\"inner\":1}",
                Setting.JsonExport.removeOuterBraces("{\"outer\":{\"inner\":1}}"));
    }

    @Test
    public void bracesInsideStringValuesAreKept() {
        assertEquals("\"text\":\"a } b\"",
                Setting.JsonExport.removeOuterBraces("{\"text\":\"a } b\"}"));
    }

    @Test
    public void emptyObjectHasNoContent() {
        assertEquals("", Setting.JsonExport.removeOuterBraces("{}"));
    }

    @Test
    public void anImportWithoutBracesGetsThemBack() {
        assertEquals("{\"first\":1}", Setting.JsonExport.restoreOuterBraces("\"first\":1"));
        assertEquals("{\"first\":1}", Setting.JsonExport.restoreOuterBraces("{\"first\":1}"));
    }

    @Test
    public void aWholeJsonIsNotWrappedTwice() {
        String whole = "  {\"outer\":{\"inner\":1}}  ";
        assertEquals(whole, Setting.JsonExport.restoreOuterBraces(whole));
    }

    @Test
    public void anExportRoundTripsThroughImport() {
        String export = "{\"first\":1,\"second\":\"two\"}";
        assertEquals(export, Setting.JsonExport.restoreOuterBraces(Setting.JsonExport.removeOuterBraces(export)));
    }
}
