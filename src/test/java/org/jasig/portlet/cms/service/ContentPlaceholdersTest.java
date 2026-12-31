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
import static org.junit.Assert.assertNull;

import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;

/** Tests how placeholders in content are replaced when the content is shown. */
public class ContentPlaceholdersTest {

    private static final String TEXT = "<b class=\"x\">Tom's & co</b>";
    private static final String ESCAPED_TEXT =
            "&lt;b class=&quot;x&quot;&gt;Tom&#39;s &amp; co&lt;/b&gt;";

    private final Map<String, Object> properties = new HashMap<>();
    private ContentPlaceholders placeholders;
    private AntiSamyStringCleaningService cleaningService;

    @Before
    public void setUp() throws Exception {
        properties.put("help.phone", "555-0100");
        properties.put("help.text", TEXT);
        properties.put("not.listed", "a setting");
        placeholders = create("help.phone, help.text,help.missing,help.path");
        cleaningService = new AntiSamyStringCleaningService();
        cleaningService.setResource(new ClassPathResource("antisamy-configuration.xml"));
        cleaningService.setTextOnlyPolicy(
                new ClassPathResource("antisamy-textonly-configuration.xml"));
        cleaningService.afterPropertiesSet();
    }

    private ContentPlaceholders create(String names) {
        final MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(new MapPropertySource("test", properties));
        return new ContentPlaceholders(new PropertySourcesPropertyResolver(sources), names);
    }

    @Test
    public void replacesListedProperty() {
        assertEquals(
                "<p>Call 555-0100 or 555-0100.</p>",
                placeholders.replace("<p>Call ${help.phone} or ${help.phone:0}.</p>"));
    }

    @Test
    public void leavesOtherPropertiesAsWritten() {
        final String content =
                "<p>${not.listed} ${not.listed:a} ${user.home} ${help.phone.x} ${ help.phone }</p>";
        assertEquals(content, placeholders.replace(content));
        assertEquals("${help.phone}", create("").replace("${help.phone}"));
    }

    @Test
    public void usesDefaultOfListedPropertyWithoutValue() {
        assertEquals("a &amp; b", placeholders.replace("${help.missing:a &amp; b}"));
        assertEquals("", placeholders.replace("${help.missing:}"));
        assertEquals("${help.missing}", placeholders.replace("${help.missing}"));
    }

    @Test
    public void showsValueAsTextBetweenTags() {
        assertEquals("<p>" + ESCAPED_TEXT + "</p>", placeholders.replace("<p>${help.text}</p>"));
    }

    @Test
    public void keepsValueInsideAttribute() {
        assertEquals(
                "<p title=\"" + ESCAPED_TEXT + "\"><a href=\"/x?q=" + ESCAPED_TEXT + "\">a</a></p>",
                placeholders.replace(
                        "<p title=\"${help.text}\"><a href=\"/x?q=${help.text}\">a</a></p>"));
    }

    @Test
    public void replacesOnlyWithinOneTextOrAttribute() {
        for (final String content :
                new String[] {
                    "<p title=\"${help.missing:\">a</p>}",
                    "<p title='${help.missing:'>a</p>}",
                    "<p>${help.missing:<b>a</b>}</p>",
                    "<p>${help.missing:{a}</p>",
                }) {
            assertEquals(content, placeholders.replace(content));
        }
    }

    @Test
    public void replacesOnce() {
        properties.put("help.phone", "$1 \\ $");
        assertEquals("$1 \\ $", placeholders.replace("${help.phone}"));
        properties.put("help.phone", "$");
        assertEquals("${help.text}", placeholders.replace("${help.phone}{help.text}"));
    }

    @Test
    public void savedAddressHasNoPlaceholder() {
        properties.put("help.path", "javascript:void(0)");
        final String shown =
                placeholders.replace(
                        cleaningService.getSafeContent(
                                "<p><a href=\"${help.path}\">a</a>"
                                        + "<img src=\"${help.path}\" alt=\"b\"></p>"));
        assertFalse(shown, shown.contains("javascript"));
        assertFalse(shown, shown.contains("help.path"));
    }

    @Test
    public void takesNoContent() {
        assertNull(placeholders.replace(null));
        assertEquals("", placeholders.replace(""));
    }
}
