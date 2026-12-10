package org.sagebionetworks.web.client.widget.accessrequirements;

import com.google.gwt.user.client.ui.IsWidget;
import com.google.gwt.user.client.ui.Widget;
import javax.inject.Inject;
import org.gwtbootstrap3.client.ui.constants.ButtonSize;
import org.gwtbootstrap3.client.ui.constants.ButtonType;
import org.sagebionetworks.repo.model.AccessRequirement;
import org.sagebionetworks.repo.model.JsonSchemaAccessRequirement;
import org.sagebionetworks.web.client.utils.CallbackP;
import org.sagebionetworks.web.client.view.DivView;
import org.sagebionetworks.web.client.widget.Button;
import org.sagebionetworks.web.client.widget.asynch.IsACTMemberAsyncHandler;
import org.sagebionetworks.web.client.widget.entity.controller.SynapseAlert;
import org.sagebionetworks.web.client.widget.entity.renderer.IntendedDataUseReportWidget;
import org.sagebionetworks.web.client.widget.modal.DialogView;

public class IntendedDataUseReportButton implements IsWidget {

  public static final String IDU_MODAL_FIELD_NAME = "Markdown";
  public static final String IDU_MODAL_TITLE =
    "Approved Intended Data Use Statements";
  public static final String GENERATE_REPORT_BUTTON_TEXT =
    "Generate IDU Report";
  public static final String APPROVED_SUBMISSIONS_MODAL_TITLE =
    "Approved Submissions";
  public static final String GENERATE_APPROVED_SUBMISSIONS_REPORT_BUTTON_TEXT =
    "Generate Approved Submissions Report";
  public static final String USE_IDU_REPORT_WIDGET_MESSAGE =
    "Please use the dynamic IDU Report wiki widget instead of this snapshot. ";
  public static final String USE_REPORT_WIDGET_MESSAGE =
    "Please use the dynamic report wiki widget instead of this snapshot. ";
  public Button button;
  public IsACTMemberAsyncHandler isACTMemberAsyncHandler;
  AccessRequirement ar;
  DialogView dialog;
  IntendedDataUseReportWidget iduReportWidget;
  SynapseAlert synAlert;
  DivView divView;

  @Inject
  public IntendedDataUseReportButton(
    Button button,
    IsACTMemberAsyncHandler isACTMemberAsyncHandler,
    DialogView dialog,
    DivView divView,
    SynapseAlert synAlert,
    IntendedDataUseReportWidget iduReportWidget
  ) {
    this.button = button;
    this.isACTMemberAsyncHandler = isACTMemberAsyncHandler;
    this.dialog = dialog;
    this.iduReportWidget = iduReportWidget;
    this.synAlert = synAlert;
    this.divView = divView;
    divView.add(synAlert);
    divView.add(iduReportWidget);
    dialog.addStyleName("modal-fullscreen");
    button.setVisible(false);
    button.addStyleName("margin-left-10");
    button.addClickHandler(event -> {
      iduReportWidget.configure(ar.getId().toString());
      dialog.show();
    });
  }

  public void configure(AccessRequirement ar) {
    // A JsonSchemaAccessRequirement reports the public answers of its form template, not an IDU
    boolean isJsonSchemaAr = ar instanceof JsonSchemaAccessRequirement;
    synAlert.showError(
      (isJsonSchemaAr
          ? USE_REPORT_WIDGET_MESSAGE
          : USE_IDU_REPORT_WIDGET_MESSAGE) +
      "${iduReport?accessRestrictionId=" +
      ar.getId() +
      "}"
    );
    dialog.configure(
      isJsonSchemaAr ? APPROVED_SUBMISSIONS_MODAL_TITLE : IDU_MODAL_TITLE,
      divView,
      null,
      "Cancel",
      null,
      true
    );
    button.setText(
      isJsonSchemaAr
        ? GENERATE_APPROVED_SUBMISSIONS_REPORT_BUTTON_TEXT
        : GENERATE_REPORT_BUTTON_TEXT
    );
    button.setSize(ButtonSize.DEFAULT);
    button.setType(ButtonType.DEFAULT);
    this.ar = ar;
    showIfACTMember();
  }

  private void showIfACTMember() {
    isACTMemberAsyncHandler.isACTActionAvailable(
      new CallbackP<Boolean>() {
        @Override
        public void invoke(Boolean isACTMember) {
          button.setVisible(isACTMember);
        }
      }
    );
  }

  public Widget asWidget() {
    return button.asWidget();
  }
}
