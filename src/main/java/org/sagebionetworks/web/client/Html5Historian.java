package org.sagebionetworks.web.client;

import com.google.gwt.event.logical.shared.HasValueChangeHandlers;
import com.google.gwt.event.logical.shared.ValueChangeEvent;
import com.google.gwt.event.logical.shared.ValueChangeHandler;
import com.google.gwt.event.shared.GwtEvent;
import com.google.gwt.event.shared.HandlerRegistration;
import com.google.gwt.event.shared.SimpleEventBus;
import com.google.gwt.place.shared.PlaceHistoryHandler.Historian;
import elemental2.dom.DomGlobal;
import java.util.function.Consumer;
import org.sagebionetworks.web.client.jsinterop.swcapp.SWCHistory;

/**
 * An {@link Historian} on the app router's history (SRC {@code SWCApp}), which is the only listener for Back/Forward.
 */
public class Html5Historian
  implements
    Historian,
    // allows the use of ValueChangeEvent.fire()
    HasValueChangeHandlers<String> {

  private static SWCHistory history;

  private final SimpleEventBus handlers = new SimpleEventBus();

  /** Set once at startup, before any history token is read or written. */
  public static void setHistory(SWCHistory appHistory) {
    history = appHistory;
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

  /**
   * Reports URL changes that GWT did not make (Back/Forward, React router navigation). A change within the same
   * React feature is not a place change: it goes to {@code onSamePage} instead of the value change handlers.
   */
  public void listen(Consumer<String> onSamePage) {
    history.listen((path, isNewOwner) -> {
      String token = path.substring(1);
      if (isNewOwner) {
        ValueChangeEvent.fire(this, token);
      } else {
        onSamePage.accept(token);
      }
    });
  }

  @Override
  public String getToken() {
    return history.getPath().substring(1);
  }

  @Override
  public void newItem(String token, boolean issueEvent) {
    if (getToken().equals(token)) { // not sure if this is needed, but just in case
      return;
    }
    history.push("/" + token);
    if (issueEvent) {
      ValueChangeEvent.fire(this, token);
    }
  }

  public void replaceItem(String token, boolean issueEvent) {
    if (getToken().equals(token)) { // not sure if this is needed, but just in case
      return;
    }
    history.replace("/" + token);
    if (issueEvent) {
      ValueChangeEvent.fire(this, token);
    }
  }

  /** Adds a history entry for the current page with a new fragment (e.g. a table query). */
  public void pushHash(String hash) {
    history.push(history.getPath() + DomGlobal.location.search + hash);
  }

  @Override
  public void fireEvent(GwtEvent<?> event) {
    this.handlers.fireEvent(event);
  }
}
