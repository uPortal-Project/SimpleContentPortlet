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
package org.jasig.portlet.cms.mvc.portlet;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import javax.portlet.Event;
import javax.portlet.EventRequest;
import javax.portlet.EventResponse;

import org.apereo.portal.search.SearchRequest;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

@RunWith(MockitoJUnitRunner.class)
public class SearchContentControllerTest {
   @Mock EventRequest request;
   @Mock EventResponse response;

   SearchContentController controller = new SearchContentController();

   @Test
   public void testSearchContentNullSearchRequest() {
      var event = mock(Event.class);

      when(event.getValue()).thenReturn(null);
      when(request.getEvent()).thenReturn(event);

      controller.searchContent(request, response);

      verifyNoInteractions(response);
   }

   @Test
   public void testSearchContentNullTerms() {
      var event = mock(Event.class);
      var searchRequest = mock(SearchRequest.class);

      when(event.getValue()).thenReturn(searchRequest);
      when(request.getEvent()).thenReturn(event);
      when(searchRequest.getSearchTerms()).thenReturn(null);

      controller.searchContent(request, response);

      verifyNoInteractions(response);
   }
}
