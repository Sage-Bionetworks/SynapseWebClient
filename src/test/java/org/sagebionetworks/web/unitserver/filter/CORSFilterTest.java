package org.sagebionetworks.web.unitserver.filter;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.sagebionetworks.web.server.servlet.filter.CORSFilter.ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER;
import static org.sagebionetworks.web.server.servlet.filter.CORSFilter.ACCESS_CONTROL_ALLOW_ORIGIN_HEADER;
import static org.sagebionetworks.web.server.servlet.filter.CORSFilter.DEFAULT_ALLOW_ORIGIN;
import static org.sagebionetworks.web.server.servlet.filter.CORSFilter.ORIGIN_HEADER;
import static org.sagebionetworks.web.server.servlet.filter.CORSFilter.SYNAPSE_ORG_SUFFIX;
import static org.sagebionetworks.web.server.servlet.filter.CORSFilter.TIMING_ALLOW_ORIGIN_HEADER;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.sagebionetworks.web.server.servlet.filter.CORSFilter;

@RunWith(MockitoJUnitRunner.Silent.class)
public class CORSFilterTest {

  CORSFilter filter;

  @Mock
  HttpServletRequest mockRequest;

  @Mock
  HttpServletResponse mockResponse;

  @Mock
  FilterChain mockFilterChain;

  @Captor
  ArgumentCaptor<String> stringCaptor;

  @Before
  public void setUp() {
    filter = new CORSFilter();
    when(mockRequest.getHeader(ORIGIN_HEADER))
      .thenReturn("https://tst" + SYNAPSE_ORG_SUFFIX); // https://tst.synapse.org
  }

  @Test
  public void testSynapseOrg() throws ServletException, IOException {
    // we are in a .synapse.org subdomain
    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    // verify allow origin header set to the specific origin
    verify(mockResponse)
      .addHeader(
        eq(ACCESS_CONTROL_ALLOW_ORIGIN_HEADER),
        stringCaptor.capture()
      );
    String allowOriginHeaderValue = stringCaptor.getValue();
    assertEquals("https://tst.synapse.org", allowOriginHeaderValue);
    // and Access-Control-Allow-Credentials is set to true
    verify(mockResponse)
      .addHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER, "true");
  }

  @Test
  public void testStagingAccountsSynapseOrg()
    throws ServletException, IOException {
    when(mockRequest.getHeader(ORIGIN_HEADER))
      .thenReturn("https://staging.accounts" + SYNAPSE_ORG_SUFFIX); // SWC-6399: explicitly test https://staging.accounts.synapse.org
    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    // verify allow origin header set to the specific origin
    verify(mockResponse)
      .addHeader(
        eq(ACCESS_CONTROL_ALLOW_ORIGIN_HEADER),
        stringCaptor.capture()
      );
    String allowOriginHeaderValue = stringCaptor.getValue();
    assertEquals(
      "https://staging.accounts.synapse.org",
      allowOriginHeaderValue
    );
    // and Access-Control-Allow-Credentials is set to true
    verify(mockResponse)
      .addHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER, "true");
  }

  @Test
  public void testStagingAccountsSageBioSynapseOrg()
    throws ServletException, IOException {
    when(mockRequest.getHeader(ORIGIN_HEADER))
      .thenReturn(
        "https://staging.accounts.sagebionetworks" + SYNAPSE_ORG_SUFFIX
      ); // SWC-6399: explicitly test https://staging.accounts.sagebionetworks.synapse.org
    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    // verify allow origin header set to the specific origin
    verify(mockResponse)
      .addHeader(
        eq(ACCESS_CONTROL_ALLOW_ORIGIN_HEADER),
        stringCaptor.capture()
      );
    String allowOriginHeaderValue = stringCaptor.getValue();
    assertEquals(
      "https://staging.accounts.sagebionetworks.synapse.org",
      allowOriginHeaderValue
    );
    // and Access-Control-Allow-Credentials is set to true
    verify(mockResponse)
      .addHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER, "true");
  }

  @Test
  public void testInvalidSubdomainCannotUseCredentials()
    throws ServletException, IOException {
    // See SWC-6374, SWC-6383
    // we are in a .synapse.org subdomain, but not one that is known to exist
    when(mockRequest.getHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER))
      .thenReturn(Boolean.TRUE.toString());
    when(mockRequest.getHeader(ORIGIN_HEADER))
      .thenReturn("https://notarealsubdomain" + SYNAPSE_ORG_SUFFIX); // https://notarealsubdomain.synapse.org

    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    // verify allow origin header set to * (causes CORS preflight to fail browserside)
    verify(mockResponse)
      .addHeader(ACCESS_CONTROL_ALLOW_ORIGIN_HEADER, DEFAULT_ALLOW_ORIGIN);
    // and Access-Control-Allow-Credentials is not added to the response
    verify(mockResponse, never())
      .addHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER, "true");
  }

  @Test
  public void testNotSynapseOrg() throws ServletException, IOException {
    // we are not in a .synapse.org subdomain
    when(mockRequest.getHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER))
      .thenReturn(Boolean.TRUE.toString());
    when(mockRequest.getHeader(ORIGIN_HEADER)).thenReturn("tst.notsynapse.org");

    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    // verify allow origin header set to * (causes CORS preflight to fail browserside)
    verify(mockResponse)
      .addHeader(ACCESS_CONTROL_ALLOW_ORIGIN_HEADER, DEFAULT_ALLOW_ORIGIN);
    // and Access-Control-Allow-Credentials is not added to the response
    verify(mockResponse, never())
      .addHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER, "true");
  }

  @Test
  public void testPreviewAccountsOrigin() throws ServletException, IOException {
    when(mockRequest.getServerName())
      .thenReturn("abc.previews.dev.synapse.org");
    when(mockRequest.getHeader(ORIGIN_HEADER))
      .thenReturn("https://accounts-abc.previews.dev.synapse.org");

    // call under test
    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    verify(mockResponse)
      .addHeader(
        ACCESS_CONTROL_ALLOW_ORIGIN_HEADER,
        "https://accounts-abc.previews.dev.synapse.org"
      );
    verify(mockResponse)
      .addHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER, "true");
  }

  @Test
  public void testOtherPreviewOriginCannotUseCredentials()
    throws ServletException, IOException {
    when(mockRequest.getServerName())
      .thenReturn("abc.previews.dev.synapse.org");
    String[] origins = {
      "https://accounts-xyz.previews.dev.synapse.org",
      "https://xyz.previews.dev.synapse.org",
      "http://accounts-abc.previews.dev.synapse.org",
    };
    for (String origin : origins) {
      when(mockRequest.getHeader(ORIGIN_HEADER)).thenReturn(origin);

      // call under test
      filter.testFilter(mockRequest, mockResponse, mockFilterChain);
    }

    verify(mockResponse, times(origins.length))
      .addHeader(ACCESS_CONTROL_ALLOW_ORIGIN_HEADER, DEFAULT_ALLOW_ORIGIN);
    verify(mockResponse, never())
      .addHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER, "true");
  }

  @Test
  public void testPreviewAccountsOriginOnNonPreviewHostCannotUseCredentials()
    throws ServletException, IOException {
    when(mockRequest.getServerName()).thenReturn("www.synapse.org");
    when(mockRequest.getHeader(ORIGIN_HEADER))
      .thenReturn("https://accounts-abc.previews.dev.synapse.org");

    // call under test
    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    verify(mockResponse)
      .addHeader(ACCESS_CONTROL_ALLOW_ORIGIN_HEADER, DEFAULT_ALLOW_ORIGIN);
    verify(mockResponse, never())
      .addHeader(ACCESS_CONTROL_ALLOW_CREDENTIALS_HEADER, "true");
  }

  @Test
  public void testTimingAllowOriginSetOnStaticAssets()
    throws ServletException, IOException {
    // SWC-7865/SWC-7954: client-side chunk-load diagnostics read cross-origin
    // PerformanceResourceTiming size fields, which silently read as 0 without
    // this header.
    when(mockRequest.getRequestURI())
      .thenReturn("/generated/vite/assets/main-D2GRFy7k.js");

    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    verify(mockResponse)
      .addHeader(TIMING_ALLOW_ORIGIN_HEADER, DEFAULT_ALLOW_ORIGIN);
  }

  @Test
  public void testTimingAllowOriginSetOnAssetsBehindTheCdnRedirector()
    throws ServletException, IOException {
    // A lazily loaded chunk is requested at both URLs, so both need the header
    // for the diagnostics to see a duplicate fetch.
    when(mockRequest.getRequestURI())
      .thenReturn("/Portal/cdn/generated/vite/assets/main-D2GRFy7k.js");

    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    verify(mockResponse)
      .addHeader(TIMING_ALLOW_ORIGIN_HEADER, DEFAULT_ALLOW_ORIGIN);
  }

  @Test
  public void testTimingAllowOriginNotSetOnApplicationEndpoints()
    throws ServletException, IOException {
    // `Timing-Allow-Origin: *` lets any origin read a response's size even when
    // the CORS check denied it the body, so on an authenticated endpoint it
    // must not be present.
    when(mockRequest.getRequestURI()).thenReturn("/Portal/synapseclient");

    filter.testFilter(mockRequest, mockResponse, mockFilterChain);

    verify(mockResponse, never())
      .addHeader(eq(TIMING_ALLOW_ORIGIN_HEADER), anyString());
  }
}
