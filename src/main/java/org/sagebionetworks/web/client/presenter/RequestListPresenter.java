package org.sagebionetworks.web.client.presenter;

import com.google.gwt.activity.shared.AbstractActivity;
import com.google.gwt.event.shared.EventBus;
import com.google.gwt.user.client.ui.AcceptsOneWidget;
import javax.inject.Inject;
import org.sagebionetworks.web.client.place.RequestListPlace;
import org.sagebionetworks.web.client.view.RequestListPageView;

public class RequestListPresenter
  extends AbstractActivity
  implements Presenter<RequestListPlace> {

  private RequestListPageView view;

  @Inject
  public RequestListPresenter(RequestListPageView view) {
    this.view = view;
  }

  @Override
  public void start(AcceptsOneWidget panel, EventBus eventBus) {
    panel.setWidget(view.asWidget());
  }

  @Override
  public void setPlace(final RequestListPlace place) {
    view.render();
  }
}
