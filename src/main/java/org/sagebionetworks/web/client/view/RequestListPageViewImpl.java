package org.sagebionetworks.web.client.view;

import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.Widget;
import javax.inject.Inject;
import org.sagebionetworks.web.client.jsinterop.React;
import org.sagebionetworks.web.client.jsinterop.ReactElement;
import org.sagebionetworks.web.client.jsinterop.RequestListPageProps;
import org.sagebionetworks.web.client.jsinterop.SRC;
import org.sagebionetworks.web.client.widget.ReactComponent;
import org.sagebionetworks.web.client.widget.header.Header;

public class RequestListPageViewImpl implements RequestListPageView {

  ReactComponent container;

  private Header headerWidget;

  @Inject
  public RequestListPageViewImpl(Header headerWidget) {
    container = new ReactComponent();
    this.headerWidget = headerWidget;
  }

  @Override
  public void render() {
    Window.scrollTo(0, 0); // scroll user to top of page
    headerWidget.configure();
    RequestListPageProps props = RequestListPageProps.create();
    ReactElement component = React.createElementWithSynapseContext(
      SRC.SynapseComponents.RequestListPage,
      props
    );
    container.render(component);
  }

  @Override
  public Widget asWidget() {
    return container.asWidget();
  }
}
