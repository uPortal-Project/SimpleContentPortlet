/**
 * Licensed to Apereo under one or more contributor license
 * agreements. See the NOTICE file distributed with this work
 * for additional information regarding copyright ownership.
 * Apereo licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License.  You may obtain a
 * copy of the License at the following location:
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.jasig.portlet.cms.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.apache.html.dom.HTMLDocumentImpl;
import org.cyberneko.html.parsers.DOMFragmentParser;
import org.junit.Before;
import org.junit.Test;
import org.springframework.core.io.ClassPathResource;
import org.w3c.dom.DocumentFragment;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/** Tests what the content policy that the portlet ships keeps and removes. */
public class ContentPolicyTest {

    private AntiSamyStringCleaningService cleaningService;

    @Before
    public void setUp() throws Exception {
        cleaningService = new AntiSamyStringCleaningService();
        cleaningService.setResource(new ClassPathResource("antisamy-configuration.xml"));
        cleaningService.setTextOnlyPolicy(
                new ClassPathResource("antisamy-textonly-configuration.xml"));
        cleaningService.afterPropertiesSet();
    }

    @Test
    public void keepsStrikethrough() throws Exception {
        final List<Element> elements = clean("<p>a <s>b</s></p>");
        assertEquals("[p, s]", names(elements));
        assertEquals("b", elements.get(1).getTextContent());
    }

    @Test
    public void removesScriptsFromStrikethrough() throws Exception {
        final List<Element> elements =
                clean(
                        "<p><s onclick=\"javascript:void(0)\" href=\"/x\">"
                                + "b<script>x()</script></s></p>");
        assertEquals("[p, s]", names(elements));
        assertEquals("{}", attributes(elements.get(1)).toString());
        assertEquals("b", elements.get(1).getTextContent());
    }

    @Test
    public void keepsTableCaption() throws Exception {
        final List<Element> elements =
                clean("<table><caption>Hours</caption><tbody><tr><td>9</td></tr></tbody></table>");
        assertEquals("[table, caption, tbody, tr, td]", names(elements));
        assertEquals("Hours", elements.get(1).getTextContent());
    }

    @Test
    public void keepsFormattingInStrikethroughAndCaption() throws Exception {
        final List<Element> elements =
                clean(
                        "<p><s>a <em>b</em></s></p>"
                                + "<table><caption>c <strong>d</strong></caption>"
                                + "<tbody><tr><td>9</td></tr></tbody></table>");
        assertEquals("[p, s, em, table, caption, strong, tbody, tr, td]", names(elements));
    }

    @Test
    public void removesScriptsFromTableCaption() throws Exception {
        final List<Element> elements =
                clean(
                        "<table><caption onclick=\"javascript:void(0)\" background=\"/x.png\""
                                + " href=\"/x\" onmouseover=\"x()\">"
                                + "Hours<script>x()</script></caption>"
                                + "<tbody><tr><td>9</td></tr></tbody></table>");
        assertEquals("[table, caption, tbody, tr, td]", names(elements));
        assertEquals("{}", attributes(elements.get(1)).toString());
        assertEquals("Hours", elements.get(1).getTextContent());
    }

    @Test
    public void keepsPunctuationInAlternativeText() throws Exception {
        assertAlt("What's new? 50% & more: yes!", "What's new? 50% &amp; more: yes!");
        assertAlt("Bibliothèque 図書館", "Bibliothèque 図書館");
        assertAlt("", "");
    }

    @Test
    public void quotesStayInsideAlternativeText() throws Exception {
        assertAlt("\" onerror=\"x()", "&quot; onerror=&quot;x()");
        assertAlt("' onerror='x()", "' onerror='x()");
        assertAlt("&quot; onerror=&quot;x()", "&amp;quot; onerror=&amp;quot;x()");
    }

    @Test
    public void refusesMarkupAndPlaceholdersInAlternativeText() throws Exception {
        for (final String alt :
                new String[] {
                    "a &lt; b", "a &gt; b", "a {b}", "${b", "b}", "&quot;&gt;&lt;script&gt;x()&lt;/script&gt;", "&quot;><b>x</b>"
                }) {
            final List<Element> elements = clean("<p><img src=\"/i.png\" alt=\"" + alt + "\"></p>");
            assertEquals(alt, "[p, img]", names(elements));
            assertEquals(alt, "{src=/i.png}", attributes(elements.get(1)).toString());
        }
    }

    @Test
    public void refusesScriptsInOtherImageAttributes() throws Exception {
        final String cleaned =
                cleaningService.getSafeContent(
                        "<p>a<img src=\"javascript:x()\" onerror=\"x()\" alt=\"What's new?\"></p>");
        assertFalse(cleaned, cleaned.contains("javascript"));
        assertFalse(cleaned, cleaned.contains("onerror"));
    }

    @Test
    public void keepsOnlyWordsInSwitches() throws Exception {
        final List<Element> elements =
                clean(
                        "<table><tbody><tr><td nowrap=\"nowrap\">a</td><td nowrap=\"{a}\">b</td>"
                                + "</tr></tbody></table>");
        assertEquals("{nowrap=nowrap}", attributes(elements.get(3)).toString());
        assertEquals("{}", attributes(elements.get(4)).toString());
    }

    @Test
    public void removesStyles() throws Exception {
        final List<Element> elements =
                clean(
                        "<style type=\"text/css\">p { color: red }</style>"
                                + "<p style=\"text-align:center\" class=\"lead\">a "
                                + "<span style=\"\">b</span></p>");
        assertEquals("[p, span]", names(elements));
        assertEquals("{class=lead}", attributes(elements.get(0)).toString());
        assertEquals("{}", attributes(elements.get(1)).toString());
        assertEquals("a b", elements.get(0).getTextContent());
    }

    @Test
    public void keepsContentAfterStyleElement() throws Exception {
        for (final String end : new String[] {"</style>", "</style >", "</STYLE\n\t>", "</style/>"}) {
            final List<Element> elements = clean("<style>p { color: red }" + end + "<p>a</p>");
            assertEquals(end, "[p]", names(elements));
            assertEquals(end, "a", elements.get(0).getTextContent());
        }
    }

    @Test
    public void writesCdataSectionsAsText() throws Exception {
        for (final String[] section :
                new String[][] {
                    {"<![CDATA[a & <b>b</b>]]>", "a & <b>b</b>"},
                    {"<![cdata[a]]>", "a"},
                    {"<![CDATA[><img src=\"/i.png\">]]>", "><img src=\"/i.png\">"},
                    {"<![CDATA[a]]><![CDATA[b]]>", "ab"},
                    {"<![CDATA[]]>a", "a"},
                    {"<![CDATA[a ]] > ]>b]]>", "a ]] > ]>b"},
                    {"<![CDATA[<i>a</i>", "<![CDATA[a"},
                    {"<![CD\u0000ATA[<i>a</i>]]>", "<i>a</i>"},
                    {"<![\u000BCDATA\uFFFE[<i>a</i>]]>", "<i>a</i>"},
                    {"<![CDATA\uD800[<i>a</i>]]>", "<i>a</i>"},
                    {"<![CD<![CDATA[]]>ATA[<i>a</i>]]>", "<![CDATA[a]]>"},
                    {"<![CD<![CDATA[ATA[]]><i>a</i>", "<![CDATA[a"},
                }) {
            final String saved = cleaningService.getSafeContent("<div>" + section[0] + "</div>");
            assertFalse(saved, saved.toUpperCase().contains("<![CDATA["));
            final List<Element> elements = clean("<div>" + section[0] + "</div>");
            assertEquals(section[0], "div", elements.get(0).getTagName().toLowerCase());
            assertEquals(section[0], 0, countOf("img", elements));
            assertEquals(
                    section[0],
                    section[1],
                    elements.get(0).getTextContent().trim());
        }
    }

    @Test
    public void keepsContentAfterUnfinishedSection() throws Exception {
        for (final String before :
                new String[] {"<!-- <![CDATA[ -->", "<p title=\"<![CDATA[\">a</p>", "<![CDATA["}) {
            final List<Element> elements = clean(before + "<p class=\"last\">b</p>");
            assertEquals(before, "b", elements.get(elements.size() - 1).getTextContent());
            assertEquals(
                    before,
                    "{class=last}",
                    attributes(elements.get(elements.size() - 1)).toString());
        }
    }

    @Test
    public void keepsCharactersOfEveryPlane() throws Exception {
        assertEquals(
                "\uD83D\uDE00 \u56F3 \u00E9",
                clean("<p>\uD83D\uDE00 \u56F3 \u00E9</p>").get(0).getTextContent().trim());
    }

    @Test
    public void leavesOutProcessingInstructions() throws Exception {
        for (final String[] sample :
                new String[][] {
                    {"a<?x b ?>c", "a c"},
                    {"a<?xml:namespace prefix=\"o\" ns=\"urn:x\" />c", "a c"},
                    {"a<?x ><i>b</i>?>c", "a b?>c"},
                    {"a<<?x>?y ><i>b</i>", "a< ?y >b"},
                    {"a<?\u0000x ><i>b</i>", "a b"},
                    {"a<\u0001?x ><i>b</i>", "a b"},
                    {"a<?<![CDATA[x]]>b", "a"},
                    {"<![CDATA[<?x ?>]]>b", "<?x ?>b"},
                    {"a<?x b", "a"},
                }) {
            final String saved = cleaningService.getSafeContent("<div>" + sample[0] + "</div>");
            assertFalse(saved, saved.contains("<?"));
            final List<Element> elements = clean("<div>" + sample[0] + "</div>");
            assertEquals(sample[0], sample[1], elements.get(0).getTextContent().trim());
        }
    }

    @Test
    public void cleansImageAfterProcessingInstruction() throws Exception {
        final List<Element> elements =
                clean("<p><?x ><img src=\"/i.png\" onerror=\"x()\" alt=\"a\">?></p>");
        assertEquals("[p, img]", names(elements));
        assertEquals("{alt=a, src=/i.png}", attributes(elements.get(1)).toString());
    }

    @Test
    public void searchTextHasNoProcessingInstruction() {
        final String text = cleaningService.getTextContent("<p>a<?x ?> word<?y</p>");
        assertFalse(text, text.contains("<"));
        assertTrue(text, text.contains("word"));
    }

    @Test(timeout = 5000)
    public void savesManyUnfinishedInstructionsQuickly() {
        final StringBuilder content = new StringBuilder("<p>a</p>");
        for (int i = 0; i < 100000; i++) {
            content.append("<?x ");
        }
        assertTrue(cleaningService.getSafeContent(content.toString()).contains("<p>a</p>"));
    }

    @Test
    public void searchTextHasNoCdataSection() {
        final String text = cleaningService.getTextContent("<p><![CDATA[<i>a word</i>]]></p>");
        assertFalse(text, text.contains("<"));
        assertTrue(text, text.contains("a word"));
    }

    @Test(timeout = 5000)
    public void savesManyUnfinishedSectionsQuickly() {
        final StringBuilder content = new StringBuilder("<p>a</p>");
        for (int i = 0; i < 40000; i++) {
            content.append("<![CD<![CDATA[");
        }
        assertTrue(cleaningService.getSafeContent(content.toString()).contains("<p>a</p>"));
    }

    @Test
    public void findsTextAfterStyleElement() {
        assertTrue(
                cleaningService
                        .getTextContent("<style>p { color: red }</style ><p>a word</p>")
                        .contains("a word"));
    }

    @Test(timeout = 5000)
    public void savesManyUnfinishedEndTagsQuickly() {
        final StringBuilder content = new StringBuilder("<p>a</p>");
        for (int i = 0; i < 40000; i++) {
            content.append("</style ");
        }
        assertTrue(cleaningService.getSafeContent(content.toString()).contains("<p>a</p>"));
    }

    @Test
    public void secondSaveChangesNothing() {
        final String once =
                cleaningService.getSafeContent(
                        "<p><s>a</s> <img src=\"/i.png\" alt=\"It's &quot;new&quot;\"></p>"
                                + "<table><caption>c</caption><tbody><tr><td>x</td></tr></tbody></table>");
        assertTrue(once, once.contains("<s>a</s>"));
        assertTrue(once, once.contains("<caption>c</caption>"));
        assertTrue(once, once.contains("alt=\"It's &quot;new&quot;\""));
        // The second save may only add line breaks between the blocks
        assertEquals(
                once.replaceAll("\\s+", " ").trim(),
                cleaningService.getSafeContent(once).replaceAll("\\s+", " ").trim());
    }

    /** The image keeps this alternative text, and gets no attribute but it and its address. */
    private void assertAlt(String expected, String source) throws Exception {
        final List<Element> elements = clean("<p><img src=\"/i.png\" alt=\"" + source + "\"></p>");
        assertEquals("[p, img]", names(elements));
        final Map<String, String> expectedAttributes = new TreeMap<>();
        expectedAttributes.put("alt", expected);
        expectedAttributes.put("src", "/i.png");
        assertEquals(expectedAttributes, attributes(elements.get(1)));
    }

    /** Cleans the content and parses the result, as a browser does with the rendered page. */
    private List<Element> clean(String content) throws Exception {
        final DOMFragmentParser parser = new DOMFragmentParser();
        final DocumentFragment fragment = new HTMLDocumentImpl().createDocumentFragment();
        parser.parse(
                new InputSource(new StringReader(cleaningService.getSafeContent(content))),
                fragment);
        final List<Element> elements = new ArrayList<>();
        collect(fragment, elements);
        return elements;
    }

    private static void collect(Node node, List<Element> elements) {
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element) {
                elements.add((Element) child);
            }
            collect(child, elements);
        }
    }

    private static int countOf(String name, List<Element> elements) {
        int count = 0;
        for (final Element element : elements) {
            if (element.getTagName().equalsIgnoreCase(name)) {
                count++;
            }
        }
        return count;
    }

    private static String names(List<Element> elements) {
        final List<String> names = new ArrayList<>();
        for (final Element element : elements) {
            names.add(element.getTagName().toLowerCase());
        }
        return names.toString();
    }

    private static Map<String, String> attributes(Element element) {
        final Map<String, String> result = new TreeMap<>();
        final NamedNodeMap attributes = element.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
            result.put(attributes.item(i).getNodeName(), attributes.item(i).getNodeValue());
        }
        return result;
    }
}
