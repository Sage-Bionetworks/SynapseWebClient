package org.sagebionetworks.web.server.servlet;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.Callable;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sagebionetworks.client.SynapseClient;
import org.sagebionetworks.client.exceptions.SynapseBadRequestException;
import org.sagebionetworks.client.exceptions.SynapseConflictingUpdateException;
import org.sagebionetworks.client.exceptions.SynapseDeprecatedServiceException;
import org.sagebionetworks.client.exceptions.SynapseForbiddenException;
import org.sagebionetworks.client.exceptions.SynapseLockedException;
import org.sagebionetworks.client.exceptions.SynapseNotFoundException;
import org.sagebionetworks.client.exceptions.SynapseResultNotReadyException;
import org.sagebionetworks.client.exceptions.SynapseTableUnavailableException;
import org.sagebionetworks.client.exceptions.SynapseTermsOfUseException;
import org.sagebionetworks.client.exceptions.SynapseTooManyRequestsException;
import org.sagebionetworks.client.exceptions.SynapseTwoFactorAuthRequiredException;
import org.sagebionetworks.client.exceptions.SynapseUnauthorizedException;
import org.sagebionetworks.client.exceptions.UnknownSynapseServerException;
import org.sagebionetworks.util.RetryException;
import org.sagebionetworks.util.TimeUtils;

/**
 * A Utility for creating a proxy of the Synapse Java Client where certain calls will be retried.
 *
 * @author Jay
 *
 */
public class SynapseRetryProxy {

  private static Logger log = LogManager.getLogger(SynapseRetryProxy.class);

  /** 429 Too Many Requests (RFC 6585) */
  public static final int SC_TOO_MANY_REQUESTS = 429;

  public static final int MAX_RETRY_COUNT = 10;

  /**
   * Failures that are normal outcomes of using Synapse (missing or inaccessible resources, invalid input,
   * async results that aren't ready yet), so they're logged at DEBUG.
   */
  private static final List<Class<? extends Throwable>> EXPECTED_FAILURES =
    List.of(
      SynapseBadRequestException.class,
      SynapseUnauthorizedException.class,
      SynapseForbiddenException.class,
      SynapseNotFoundException.class,
      SynapseConflictingUpdateException.class,
      SynapseLockedException.class,
      SynapseTermsOfUseException.class,
      SynapseTwoFactorAuthRequiredException.class,
      SynapseResultNotReadyException.class,
      SynapseTableUnavailableException.class
    );

  /**
   * Create a proxy of the Synapse Java that profiles all calls.
   *
   * @param toProxy
   * @return
   */
  public static SynapseClient createProxy(SynapseClient toProxy) {
    return createProxy(toProxy, log);
  }

  /** Lets tests pass a mock logger. */
  public static SynapseClient createProxy(
    SynapseClient toProxy,
    Logger logger
  ) {
    InvocationHandler handler = new SynapseInvocationHandler(toProxy, logger);
    return (SynapseClient) Proxy.newProxyInstance(
      SynapseClient.class.getClassLoader(),
      new Class[] { SynapseClient.class },
      handler
    );
  }

  /**
   * Handler that will retry the call if it encounters an error corresponding to the TOO MANY REQUESTS
   * http status
   */
  private static class SynapseInvocationHandler implements InvocationHandler {

    public SynapseInvocationHandler(SynapseClient wrapped, Logger logger) {
      super();
      this.wrapped = wrapped;
      this.logger = logger;
    }

    private SynapseClient wrapped;
    private Logger logger;

    @Override
    public Object invoke(
      Object proxy,
      final Method method,
      final Object[] args
    ) throws Throwable {
      try {
        return TimeUtils.waitForExponentialMaxRetry(
          MAX_RETRY_COUNT,
          1000,
          new Callable<Object>() {
            @Override
            public Object call() throws Exception {
              try {
                Object response = method.invoke(wrapped, args);
                return response;
              } catch (InvocationTargetException ex) {
                Throwable cause = ex.getCause();
                if (cause instanceof SynapseTooManyRequestsException) {
                  // if 429, we can retry. send full exception trace to logger.debug to inform developer that we have
                  // a problem.
                  Calendar now = Calendar.getInstance();
                  logger.debug(
                    "THROTTLED! Attempted to call " +
                    method.getName() +
                    " at " +
                    now.getTime(),
                    cause
                  );
                  throw new RetryException(cause);
                }
                throw ex;
              }
            }
          }
        );
      } catch (InvocationTargetException e) {
        // We must catch InvocationTargetException to avoid UndeclaredThrowableExceptions
        // see: http://amitstechblog.wordpress.com/2011/07/24/java-proxies-and-undeclaredthrowableexception/
        Throwable cause = e.getCause();
        logFailure(method.getName(), cause);
        throw cause;
      }
    }

    /**
     * Logs a failed call with the method name and the underlying error. log4j2.xml drops DEBUG for
     * org.sagebionetworks, so expected failures don't reach portal.log (or CloudWatch) unless DEBUG is enabled.
     */
    private void logFailure(String methodName, Throwable cause) {
      String message =
        methodName +
        " failed: " +
        cause.getClass().getSimpleName() +
        ": " +
        cause.getMessage();
      if (isExpectedFailure(cause)) {
        logger.debug(message);
      } else if (cause instanceof SynapseDeprecatedServiceException) {
        // The portal is calling an endpoint Synapse plans to remove: worth fixing, but not an outage.
        logger.warn(message);
      } else {
        logger.error(message, cause);
      }
    }
  }

  private static boolean isExpectedFailure(Throwable cause) {
    // Synapse uses this type for status codes without a dedicated exception (e.g. 409), so classify by status.
    if (cause instanceof UnknownSynapseServerException) {
      int status = ((UnknownSynapseServerException) cause).getStatusCode();
      return status >= 400 && status < 500;
    }
    return EXPECTED_FAILURES.stream().anyMatch(type -> type.isInstance(cause));
  }
}
