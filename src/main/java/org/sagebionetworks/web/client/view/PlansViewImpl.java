package org.sagebionetworks.web.client.view;

import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.Composite;
import javax.inject.Inject;
import org.sagebionetworks.web.client.jsinterop.React;
import org.sagebionetworks.web.client.jsinterop.ReactElement;
import org.sagebionetworks.web.client.jsinterop.SRC;
import org.sagebionetworks.web.client.widget.ReactComponent;
import org.sagebionetworks.web.client.widget.header.Header;

public class PlansViewImpl extends Composite implements PlansView {

  ReactComponent container;

  private Header headerWidget;

  @Inject
  public PlansViewImpl(Header headerWidget) {
    this.headerWidget = headerWidget;
    headerWidget.configure();
    container = new ReactComponent();
    initWidget(container);
  }

  @Override
  public void render() {
    headerWidget.configure();
    headerWidget.refresh();
    scrollToTop();
    ReactElement component = React.createElementWithSynapseContext(
      SRC.SynapseComponents.SynapsePlansPage
    );

    container.render(component);
  }

  public void scrollToTop() {
    Window.scrollTo(0, 0);
  }
}
