package com.hicesse.activerepetition;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.*;

/**
 * Pure JVM resource parity guard ensuring English (values/strings.xml) and
 * Indonesian (values-in/strings.xml) stay synchronized across all keys,
 * array item counts, and positional format placeholders.
 */
public class LocalizationParityTest {

    private static final Pattern VALID_FORMAT_TOKEN = Pattern.compile("%%|%(\\d+\\$[sd])");

    private static File resolveResDir() {
        File direct = new File("src/main/res");
        if (direct.isDirectory()) {
            return direct;
        }
        File nested = new File("app/src/main/res");
        if (nested.isDirectory()) {
            return nested;
        }
        throw new IllegalStateException("Could not locate app/src/main/res from working dir "
                + new File(".").getAbsolutePath());
    }

    private static Document parseXml(File file) throws Exception {
        assertTrue("Missing XML file: " + file.getPath(), file.isFile());
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setIgnoringComments(true);
        return factory.newDocumentBuilder().parse(file);
    }

    private static final class ParsedStrings {
        final Map<String, String> translatable = new LinkedHashMap<>();
        final Set<String> nonTranslatable = new LinkedHashSet<>();
        final Map<String, List<String>> stringArrays = new LinkedHashMap<>();
    }

    private static ParsedStrings loadStringsFile(File file) throws Exception {
        Document doc = parseXml(file);
        ParsedStrings out = new ParsedStrings();

        NodeList stringNodes = doc.getElementsByTagName("string");
        for (int i = 0; i < stringNodes.getLength(); i++) {
            Element el = (Element) stringNodes.item(i);
            String name = el.getAttribute("name");
            assertFalse("Unnamed <string> in " + file.getPath(), name == null || name.trim().isEmpty());
            String translatableAttr = el.getAttribute("translatable");
            if ("false".equalsIgnoreCase(translatableAttr)) {
                out.nonTranslatable.add(name);
            } else {
                String value = el.getTextContent() != null ? el.getTextContent() : "";
                assertNull("Duplicate <string name=\"" + name + "\"> in " + file.getPath(),
                        out.translatable.put(name, value));
            }
        }

        NodeList arrayNodes = doc.getElementsByTagName("string-array");
        for (int i = 0; i < arrayNodes.getLength(); i++) {
            Element el = (Element) arrayNodes.item(i);
            String name = el.getAttribute("name");
            assertFalse("Unnamed <string-array> in " + file.getPath(), name == null || name.trim().isEmpty());
            NodeList items = el.getElementsByTagName("item");
            List<String> values = new ArrayList<>(items.getLength());
            for (int j = 0; j < items.getLength(); j++) {
                String itemText = items.item(j).getTextContent();
                values.add(itemText != null ? itemText : "");
            }
            assertNull("Duplicate <string-array name=\"" + name + "\"> in " + file.getPath(),
                    out.stringArrays.put(name, values));
        }

        return out;
    }

    private static List<String> extractSortedFormatSpecifiers(String key, String value) {
        List<String> tokens = new ArrayList<>();
        Matcher m = VALID_FORMAT_TOKEN.matcher(value);
        StringBuffer stripped = new StringBuffer();
        while (m.find()) {
            String full = m.group();
            if (!"%%".equals(full)) {
                tokens.add(full);
            }
            m.appendReplacement(stripped, " ");
        }
        m.appendTail(stripped);

        assertFalse("Unescaped or unindexed '%' in string '" + key + "': " + value,
                stripped.toString().contains("%"));
        Collections.sort(tokens);
        return tokens;
    }

    @Test
    public void allTranslatableStringsExistInIndonesianWithNoOrphans() throws Exception {
        File resDir = resolveResDir();
        ParsedStrings en = loadStringsFile(new File(resDir, "values/strings.xml"));
        ParsedStrings id = loadStringsFile(new File(resDir, "values-in/strings.xml"));

        assertTrue("Expected at least 550 translatable strings", en.translatable.size() >= 550);

        Set<String> missingInId = new TreeSet<>(en.translatable.keySet());
        missingInId.removeAll(id.translatable.keySet());
        assertTrue("Missing Indonesian translations: " + missingInId, missingInId.isEmpty());

        Set<String> extraInId = new TreeSet<>(id.translatable.keySet());
        extraInId.removeAll(en.translatable.keySet());
        assertTrue("Extra orphan keys in values-in/strings.xml: " + extraInId, extraInId.isEmpty());

        for (String nonTranslatable : en.nonTranslatable) {
            assertFalse("Non-translatable key '" + nonTranslatable + "' must not appear in values-in",
                    id.translatable.containsKey(nonTranslatable) || id.nonTranslatable.contains(nonTranslatable));
        }

        for (Map.Entry<String, String> entry : id.translatable.entrySet()) {
            assertFalse("Blank Indonesian string for key '" + entry.getKey() + "'",
                    entry.getValue().trim().isEmpty());
        }
    }

    @Test
    public void allFormatSpecifiersMatchBetweenEnglishAndIndonesian() throws Exception {
        File resDir = resolveResDir();
        ParsedStrings en = loadStringsFile(new File(resDir, "values/strings.xml"));
        ParsedStrings id = loadStringsFile(new File(resDir, "values-in/strings.xml"));

        for (Map.Entry<String, String> entry : en.translatable.entrySet()) {
            String key = entry.getKey();
            String idVal = id.translatable.get(key);
            assertNotNull("Missing key in values-in: " + key, idVal);

            List<String> enTokens = extractSortedFormatSpecifiers(key + " (en)", entry.getValue());
            List<String> idTokens = extractSortedFormatSpecifiers(key + " (in)", idVal);
            assertEquals("Format placeholder mismatch for key '" + key + "'", enTokens, idTokens);
        }

        for (Map.Entry<String, List<String>> entry : en.stringArrays.entrySet()) {
            String key = entry.getKey();
            List<String> idItems = id.stringArrays.get(key);
            assertNotNull("Missing string-array in values-in: " + key, idItems);
            assertEquals("Item count mismatch in array " + key, entry.getValue().size(), idItems.size());
            for (int i = 0; i < idItems.size(); i++) {
                List<String> enTokens = extractSortedFormatSpecifiers(key + "[" + i + "] (en)", entry.getValue().get(i));
                List<String> idTokens = extractSortedFormatSpecifiers(key + "[" + i + "] (in)", idItems.get(i));
                assertEquals("Array item placeholder mismatch for " + key + "[" + i + "]", enTokens, idTokens);
            }
        }
    }

    @Test
    public void allStringArraysMatchKeyAndItemCount() throws Exception {
        File resDir = resolveResDir();
        ParsedStrings en = loadStringsFile(new File(resDir, "values/strings.xml"));
        ParsedStrings id = loadStringsFile(new File(resDir, "values-in/strings.xml"));

        assertEquals("string-array keys must match exactly",
                en.stringArrays.keySet(), id.stringArrays.keySet());
        for (Map.Entry<String, List<String>> entry : en.stringArrays.entrySet()) {
            List<String> idItems = id.stringArrays.get(entry.getKey());
            assertEquals("Item count mismatch for array " + entry.getKey(),
                    entry.getValue().size(), idItems.size());
            for (String item : idItems) {
                assertFalse("Blank array item in " + entry.getKey(), item.trim().isEmpty());
            }
        }
    }

    @Test
    public void localesConfigDeclaresEnglishAndIndonesian() throws Exception {
        File resDir = resolveResDir();
        Document doc = parseXml(new File(resDir, "xml/locales_config.xml"));
        NodeList locales = doc.getElementsByTagName("locale");
        Set<String> declared = new LinkedHashSet<>();
        for (int i = 0; i < locales.getLength(); i++) {
            Element el = (Element) locales.item(i);
            String name = el.getAttribute("android:name");
            if (name != null && !name.trim().isEmpty()) {
                declared.add(name.trim());
            }
        }
        assertTrue("locales_config.xml must declare 'en'", declared.contains("en"));
        assertTrue("locales_config.xml must declare 'id'", declared.contains("id"));
    }

    @Test
    public void backupRulesExcludeStudyLockAndLocalChatCache() throws Exception {
        File resDir = resolveResDir();
        Document fullBackup = parseXml(new File(resDir, "xml/backup_rules.xml"));
        NodeList fbExcludes = fullBackup.getElementsByTagName("exclude");
        Set<String> fbEntries = new LinkedHashSet<>();
        for (int i = 0; i < fbExcludes.getLength(); i++) {
            Element el = (Element) fbExcludes.item(i);
            fbEntries.add(el.getAttribute("domain") + ":" + el.getAttribute("path"));
        }
        assertTrue("backup_rules.xml must exclude ar_study_lock_prefs.xml",
                fbEntries.contains("sharedpref:ar_study_lock_prefs.xml"));
        assertTrue("backup_rules.xml must exclude ar_card00_chat_prefs.xml",
                fbEntries.contains("sharedpref:ar_card00_chat_prefs.xml"));
        assertTrue("backup_rules.xml must exclude app-private filesDir chat cache",
                fbEntries.contains("file:."));

        Document extraction = parseXml(new File(resDir, "xml/data_extraction_rules.xml"));
        for (String sectionTag : new String[] { "cloud-backup", "device-transfer" }) {
            NodeList sections = extraction.getElementsByTagName(sectionTag);
            assertEquals("Expected one <" + sectionTag + "> block", 1, sections.getLength());
            Element section = (Element) sections.item(0);
            NodeList exNodes = section.getElementsByTagName("exclude");
            Set<String> entries = new LinkedHashSet<>();
            for (int i = 0; i < exNodes.getLength(); i++) {
                Element el = (Element) exNodes.item(i);
                entries.add(el.getAttribute("domain") + ":" + el.getAttribute("path"));
            }
            assertTrue(sectionTag + " must exclude ar_study_lock_prefs.xml",
                    entries.contains("sharedpref:ar_study_lock_prefs.xml"));
            assertTrue(sectionTag + " must exclude ar_card00_chat_prefs.xml",
                    entries.contains("sharedpref:ar_card00_chat_prefs.xml"));
            assertTrue(sectionTag + " must exclude filesDir chat cache",
                    entries.contains("file:."));
        }
    }
}
