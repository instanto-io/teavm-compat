package io.instanto.compat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import com.google.gwt.event.logical.shared.ValueChangeEvent;
import com.google.gwt.event.logical.shared.ValueChangeHandler;
import com.google.gwt.event.shared.EventBus;
import com.google.gwt.event.shared.HandlerRegistration;
import com.google.gwt.event.shared.SimpleEventBus;
import com.google.gwt.user.client.ui.CheckBox;
import com.google.gwt.user.client.ui.Label;
import com.google.web.bindery.event.shared.Event;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class EventBusCompatibilityTest {
  @Test
  public void legacyAndBinderySubscribersShareCheckboxChanges() {
    EventBus legacy = new SimpleEventBus();
    com.google.web.bindery.event.shared.EventBus bindery = legacy;
    CheckBox box = new CheckBox();
    Label status = new Label("initial");
    StringBuilder changes = new StringBuilder();
    HandlerRegistration all =
        legacy.addHandler(ValueChangeEvent.<Boolean>getType(), e -> changes.append(e.getValue()));
    Event.Type<ValueChangeHandler<Boolean>> type = ValueChangeEvent.getType();
    com.google.web.bindery.event.shared.HandlerRegistration scoped =
        bindery.addHandlerToSource(
            type,
            box,
            e -> {
              assertSame(box, e.getSource());
              status.setText(e.getValue() ? "on" : "off");
            });

    box.addValueChangeHandler(e -> legacy.fireEventFromSource(e, box));
    box.setValue(true, true);
    assertEquals("on", status.getText());
    bindery.fireEventFromSource(new Change(false), new CheckBox());
    assertEquals("on", status.getText());
    assertEquals("truefalse", changes.toString());

    all.removeHandler();
    bindery.fireEventFromSource(new Change(false), box);
    assertEquals("off", status.getText());
    scoped.removeHandler();
    legacy.fireEventFromSource(new Change(true), box);
    assertEquals("off", status.getText());
    assertEquals("truefalse", changes.toString());
  }

  @Test
  public void legacyWrapperAlsoDispatchesPureBinderyEvents() {
    verifyReset(new SimpleEventBus());
    verifyReset(new com.google.web.bindery.event.shared.SimpleEventBus());
  }

  private static void verifyReset(com.google.web.bindery.event.shared.EventBus bus) {
    CheckBox box = new CheckBox();
    box.setValue(true);
    com.google.web.bindery.event.shared.HandlerRegistration reset =
        bus.addHandler(Reset.TYPE, () -> box.setValue(false));
    bus.fireEvent(new Reset());
    assertEquals(Boolean.FALSE, box.getValue());
    reset.removeHandler();
    box.setValue(true);
    bus.fireEvent(new Reset());
    assertEquals(Boolean.TRUE, box.getValue());
  }

  private static final class Change extends ValueChangeEvent<Boolean> {
    Change(boolean value) {
      super(value);
    }
  }

  private static final class Reset extends Event<Runnable> {
    static final Type<Runnable> TYPE = new Type<>();

    @Override
    public Type<Runnable> getAssociatedType() {
      return TYPE;
    }

    @Override
    protected void dispatch(Runnable handler) {
      handler.run();
    }
  }
}
