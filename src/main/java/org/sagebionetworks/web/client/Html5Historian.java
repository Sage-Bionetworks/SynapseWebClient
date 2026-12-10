package org.sagebionetworks.web.client;

import com.google.gwt.event.logical.shared.HasValueChangeHandlers;
import com.google.gwt.event.logical.shared.ValueChangeEvent;
import com.google.gwt.event.logical.shared.ValueChangeHandler;
import com.google.gwt.event.shared.GwtEvent;
import com.google.gwt.event.shared.HandlerRegistration;
import com.google.gwt.event.shared.SimpleEventBus;
import com.google.gwt.place.shared.PlaceHistoryHandler.Historian;
import com.google.gwt.user.client.Window;

/**
 * An {@link Historian} using HTML5's {@code pushState} and {@code onpopstate}.
 */
public class Html5Historian
  implements
    Historian,
    // allows the use of ValueChangeEvent.fire()
    HasValueChangeHandlers<String> {

  private final SimpleEventBus handlers = new SimpleEventBus();

  public Html5Historian() {
    initEvent();
  }

  @Override
  public HandlerRegistration addValueChangeHandler(
    ValueChangeHandler<String> valueChangeHandler
  ) {
    return this.handlers.addHandler(
        ValueChangeEvent.getType(),
        valueChangeHandler
      );
  }

  @Override
  public String getToken() {
    return Window.Location.getPath().substring(1);
  }

  @Override
  public void newItem(String token, boolean issueEvent) {
    if (isShown(token, getToken(), Window.Location.getQueryString(), true)) {
      return;
    }
    pushState("/" + token);
    if (issueEvent) {
      ValueChangeEvent.fire(this, getToken());
    }
  }

  /**
   * Pushes the token as the whole URL. Unlike {@link #newItem(String, boolean)}, a token without a query string
   * removes the current one (e.g. SRC clearing its search params).
   */
  public void pushItem(String token) {
    if (!isShown(token, getToken(), Window.Location.getQueryString(), false)) {
      pushState("/" + token);
    }
  }

  public void replaceItem(String token, boolean issueEvent) {
    // Compares the query string too, so a replace can remove it (e.g. SRC clearing its search params).
    if (isShown(token, getToken(), Window.Location.getQueryString(), false)) {
      return;
    }
    replaceState("/" + token);
    if (issueEvent) {
      ValueChangeEvent.fire(this, getToken());
    }
  }

  @Override
  public void fireEvent(GwtEvent<?> event) {
    this.handlers.fireEvent(event);
  }

  private native void initEvent() /*-{
    var that = this;
    var oldHandler = $wnd.onpopstate;
    $wnd.onpopstate = $entry(function(e) {
      that.@org.sagebionetworks.web.client.Html5Historian::onPopState()();
      if (oldHandler) {
        oldHandler();
      }
    });
  }-*/;

  /**
   * Whether a URL with this path (as {@link #getToken()}) and query string ("" or e.g. "?a=1") shows the token. With
   * keepQuery, as for {@link #newItem(String, boolean)}, a token without a query string leaves the URL's one alone
   * (e.g. SRC's ?replyId=), since GWT makes tokens from the path alone; without it, the token is the whole URL.
   */
  public static boolean isShown(
    String token,
    String path,
    String query,
    boolean keepQuery
  ) {
    boolean isPathOnly = keepQuery && !token.contains("?");
    return (isPathOnly ? path : path + query).equals(token);
  }

  private void onPopState() {
    ValueChangeEvent.fire(this, getToken());
  }

  /**
   * pushState and replaceState fire no popstate, so this tells SRC's GwtRouter (LOCATION_CHANGE_EVENT) that the URL
   * changed, e.g. when GWT handles a click on a link inside a React feature.
   */
  private native void pushState(String url) /*-{
    $wnd.history.pushState(null, $doc.title, url);
    $wnd.dispatchEvent(new CustomEvent('swc:locationchange', { detail: { replace: false } }));
  }-*/;

  private native void replaceState(String url) /*-{
    $wnd.history.replaceState(null, $doc.title, url);
    $wnd.dispatchEvent(new CustomEvent('swc:locationchange', { detail: { replace: true } }));
  }-*/;
}
