<%--

    Licensed to Apereo under one or more contributor license
    agreements. See the NOTICE file distributed with this work
    for additional information regarding copyright ownership.
    Apereo licenses this file to you under the Apache License,
    Version 2.0 (the "License"); you may not use this file
    except in compliance with the License.  You may obtain a
    copy of the License at the following location:

      http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing,
    software distributed under the License is distributed on an
    "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
    KIND, either express or implied.  See the License for the
    specific language governing permissions and limitations
    under the License.

--%>
<jsp:directive.include file="/WEB-INF/jsp/common/include.jsp"/>
<c:set var="n"><portlet:namespace/></c:set>
<portlet:actionURL var="formUrl" escapeXml="false"><portlet:param name="action" value="updateConfiguration"/></portlet:actionURL>
<portlet:actionURL var="cancelUrl" escapeXml="false"><portlet:param name="action" value="cancel"/></portlet:actionURL>
<spring:message var="title" code="configurationForm.title"/>

<style type="text/css">
    #${n}contentForm { min-height: 100px; padding: 10px; margin: 10px; }
    #${n}contentForm textarea { display: block; width: 100%; font-family: monospace; }
    #${n}contentForm button { margin-top: 10px; }
</style>

<h2><c:out value="${title}"/></h2>

<form:form id="${n}contentForm" modelAttribute="form" action="${formUrl}" method="post">
    <form:textarea id="${n}content" path="content" rows="20" aria-label="${title}"/>
    <button type="submit" class="btn btn-primary">
        <spring:message code="configurationForm.save"/>
    </button>
</form:form>
<form:form action="${cancelUrl}" method="post">
  <button type="submit" name="cancel" value="cancel" class="btn btn-link">
    <spring:message code="configurationForm.return"/>
  </button>
</form:form>

<%-- Content that is stored as it is may hold any HTML, so it is edited in the plain text box --%>
<c:if test="${cleanContent}">
<script type="module">
    /*
     * Puts uPortal's HTML editor, the web component up-html-editor, around the text box. The text
     * box stays as it is when the portal has no such component, or when it doesn't load in time.
     */
    const TAG = 'up-html-editor';
    const TIMEOUT = 5000;
    // A relative path of plain names: no scheme, no host, no parent folder
    const MODULE_FILE = /^[\w-]+(?:\/[\w-]+)*(?:\.[\w-]+)*\.js$/;

    /* The portal's context path is what comes before the folder, the portlet and the window state
     * in the form's address, such as /uPortal/f/welcome/p/content.ctf1/max/action.uP. */
    function portalContextPath(form) {
        const action = new URL(form.action);
        const contextPath = /^(.*?)(?:\/f\/[^/]+)?\/p\/[^/]+\/[^/]+\/action\.uP$/.exec(action.pathname);
        if (action.origin !== location.origin || !contextPath) {
            throw new Error('no address of the portal');
        }
        return contextPath[1];
    }

    async function loadEditor(contextPath) {
        const folder = location.origin + contextPath + '/webcomponents/';
        const response = await fetch(folder + 'manifest.json', { redirect: 'error' });
        if (!response.ok) {
            throw new Error('manifest.json: ' + response.status);
        }
        const entry = Object.values(await response.json())
            .find((chunk) => chunk.isEntry && chunk.name === TAG);
        if (!entry || !MODULE_FILE.test(entry.file)) {
            throw new Error('no usable entry in manifest.json');
        }
        await import(folder + entry.file);
        await customElements.whenDefined(TAG);
    }

    function tooLate() {
        return new Promise((resolve, reject) => {
            setTimeout(() => reject(new Error('not loaded in time')), TIMEOUT);
        });
    }

    // More than one when the portlet is on the page twice
    const boxes = document.querySelectorAll('textarea[id="${n}content"]');
    const typedIn = new Set();
    for (const box of boxes) {
        box.addEventListener('input', () => typedIn.add(box));
    }
    try {
        const contextPath = portalContextPath(boxes[0].form);
        await Promise.race([loadEditor(contextPath), tooLate()]);
        for (const box of boxes) {
            // Someone who has gone to the text box or typed in it goes on there
            if (box.closest(TAG) || typedIn.has(box) || document.activeElement === box) {
                continue;
            }
            const editor = document.createElement(TAG);
            editor.setAttribute('context-path', contextPath);
            editor.setAttribute('label', box.getAttribute('aria-label'));
            box.before(editor);
            editor.append(box);
        }
    } catch (error) {
        console.warn('The content is edited in a plain text box:', error.message);
    }
</script>
</c:if>
