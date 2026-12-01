package org.sagebionetworks.web.client;

import com.google.gwt.place.shared.Place;
import com.google.gwt.place.shared.PlaceChangeEvent;
import com.google.gwt.place.shared.PlaceChangeRequestEvent;
import com.google.gwt.place.shared.PlaceController;
import com.google.web.bindery.event.shared.EventBus;

/**
 * A {@link PlaceController} that keeps its current place in step with the URL, so that browser Back/Forward shows the
 * page for the URL it goes to. A page can push or replace its own URL to show another of its views without a place
 * change (an entity page's tabs, a wiki subpage, see {@link GlobalApplicationState#pushCurrentPlace(Place)}). The
 * stock PlaceController would still report the page's first place, and {@link PlaceController#goTo(Place)} does
 * nothing when asked for the current place, so Back to that first URL would change the URL but not the page.
 * <p>
 * Back/Forward away from unsaved changes is asked about by the app router (SRC {@code SWCApp}) before this hears of
 * it, so a place change it starts is never declined.
 */
public class SynapsePlaceController extends PlaceController {

  private final EventBus eventBus;
  private final Delegate delegate;
  private Place where = Place.NOWHERE;

  public SynapsePlaceController(EventBus eventBus, Delegate delegate) {
    super(eventBus, delegate);
    this.eventBus = eventBus;
    this.delegate = delegate;
    // Also follows place changes that are not made by goTo (see showAgain). Registered before any other handler, so
    // handlers of a place change see the new place.
    eventBus.addHandler(
      PlaceChangeEvent.TYPE,
      event -> where = event.getNewPlace()
    );
  }

  @Override
  public Place getWhere() {
    return where;
  }

  /**
   * Records the place for a URL that the current page pushed or replaced to show another of its views.
   */
  public void setWhere(Place place) {
    where = place;
  }

  /**
   * Shows the current place again, e.g. to reload it, which {@link #goTo(Place)} does not do. As for a place change,
   * the current page may first ask the user to confirm, e.g. to drop unsaved changes.
   */
  public void showAgain(Place place) {
    PlaceChangeRequestEvent request = new PlaceChangeRequestEvent(place);
    eventBus.fireEvent(request);
    String warning = request.getWarning();
    if (warning == null || delegate.confirm(warning)) {
      eventBus.fireEvent(new PlaceChangeEvent(place));
    }
  }
}
