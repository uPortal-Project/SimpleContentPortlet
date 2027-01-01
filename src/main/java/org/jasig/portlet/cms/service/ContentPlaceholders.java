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

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.PropertyResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

/**
 * Replaces placeholders such as <code>${help.phone}</code> or, with a default,
 * <code>${help.phone:555-0100}</code>, when content is shown.
 *
 * <p>Only the properties that <code>content.placeholders</code> names are replaced. Every other
 * placeholder stays as it is written. A value is text: it is escaped, so it can be used between
 * tags and in a quoted attribute. A placeholder has no quotes, angle brackets or braces inside, so
 * it is always within one text or one attribute.
 */
@Component
public class ContentPlaceholders {

    private static final Pattern PLACEHOLDER =
            Pattern.compile("\\$\\{([\\w.-]+)(?::([^<>\"'{}]*))?\\}");

    private final PropertyResolver propertyResolver;
    private final Set<String> names;

    @Autowired
    public ContentPlaceholders(
            PropertyResolver propertyResolver, @Value("${content.placeholders:}") String names) {
        this.propertyResolver = propertyResolver;
        this.names = new HashSet<>(Arrays.asList(StringUtils.tokenizeToStringArray(names, ",")));
    }

    /**
     * Replaces the placeholders in the content.
     *
     * @param content HTML, or null
     * @return the content with the values, or null
     */
    public String replace(String content) {
        if (content == null) {
            return null;
        }
        final Matcher matcher = PLACEHOLDER.matcher(content);
        final StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement(matcher)));
        }
        return matcher.appendTail(result).toString();
    }

    private String replacement(Matcher placeholder) {
        final String name = placeholder.group(1);
        final String defaultText = placeholder.group(2);
        if (names.contains(name)) {
            final String value = propertyResolver.getProperty(name);
            if (value != null) {
                return HtmlUtils.htmlEscape(value, "UTF-8");
            }
            if (defaultText != null) {
                // A part of the content, so it is HTML already
                return defaultText;
            }
        }
        return placeholder.group();
    }
}
