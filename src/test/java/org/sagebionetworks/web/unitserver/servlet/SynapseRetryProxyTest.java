package org.sagebionetworks.web.unitserver.servlet;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.apache.logging.log4j.Logger;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.sagebionetworks.client.SynapseClient;
import org.sagebionetworks.client.exceptions.SynapseDeprecatedServiceException;
import org.sagebionetworks.client.exceptions.SynapseNotFoundException;
import org.sagebionetworks.client.exceptions.UnknownSynapseServerException;
import org.sagebionetworks.web.server.servlet.SynapseRetryProxy;

public class SynapseRetryProxyTest {

  @Mock
  SynapseClient mockClient;

  @Mock
  Logger mockLogger;

  SynapseClient proxy;

  @Before
  public void setUp() {
    MockitoAnnotations.initMocks(this);
    proxy = SynapseRetryProxy.createProxy(mockClient, mockLogger);
  }

  private void assertCallerReceives(Throwable expected) throws Exception {
    when(mockClient.getEntityById("syn1")).thenThrow(expected);
    Throwable actual = assertThrows(
      Throwable.class,
      () -> proxy.getEntityById("syn1")
    );
    assertSame(expected, actual);
  }

  private void assertNoErrorOrWarn() {
    verify(mockLogger, never()).error(anyString(), any(Throwable.class));
    verify(mockLogger, never()).warn(anyString());
  }

  @Test
  public void notFoundIsLoggedAtDebug() throws Exception {
    assertCallerReceives(new SynapseNotFoundException("syn1 does not exist"));

    verify(mockLogger)
      .debug(
        "getEntityById failed: SynapseNotFoundException: syn1 does not exist"
      );
    assertNoErrorOrWarn();
  }

  @Test
  public void unknown4xxIsLoggedAtDebug() throws Exception {
    assertCallerReceives(new UnknownSynapseServerException(409, "conflict"));

    verify(mockLogger)
      .debug(
        "getEntityById failed: UnknownSynapseServerException: Status Code: 409 message: conflict"
      );
    assertNoErrorOrWarn();
  }

  @Test
  public void unknown5xxIsLoggedAtError() throws Exception {
    UnknownSynapseServerException cause = new UnknownSynapseServerException(
      500,
      "boom"
    );
    assertCallerReceives(cause);

    verify(mockLogger)
      .error(
        "getEntityById failed: UnknownSynapseServerException: Status Code: 500 message: boom",
        cause
      );
  }

  @Test
  public void unexpectedRuntimeExceptionIsLoggedAtError() throws Exception {
    IllegalStateException cause = new IllegalStateException("bad state");
    assertCallerReceives(cause);

    verify(mockLogger)
      .error("getEntityById failed: IllegalStateException: bad state", cause);
  }

  @Test
  public void deprecatedServiceIsLoggedAtWarn() throws Exception {
    assertCallerReceives(new SynapseDeprecatedServiceException("old endpoint"));

    verify(mockLogger)
      .warn(
        "getEntityById failed: SynapseDeprecatedServiceException: old endpoint"
      );
    verify(mockLogger, never()).error(anyString(), any(Throwable.class));
  }

  @Test
  public void successfulCallIsNotLogged() throws Exception {
    proxy.getEntityById("syn1");

    verifyNoInteractions(mockLogger);
  }
}
