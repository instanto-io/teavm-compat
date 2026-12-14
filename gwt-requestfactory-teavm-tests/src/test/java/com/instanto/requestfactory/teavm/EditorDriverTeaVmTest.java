package com.instanto.requestfactory.teavm;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.instanto.requestfactory.editor.fixture.AddressProxyImpl;
import com.instanto.requestfactory.editor.fixture.FakeContext;
import com.instanto.requestfactory.editor.fixture.PersonEditor;
import com.instanto.requestfactory.editor.fixture.PersonEditorDriver_RfEditorDriver;
import com.instanto.requestfactory.editor.fixture.PersonProxyImpl;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/** Compiles and runs the generated editor driver under TeaVM. */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class EditorDriverTeaVmTest {

  @Test
  public void generatedDriverRunsUnderTeaVm() {
    AddressProxyImpl address = new AddressProxyImpl();
    address.setCity("London");
    PersonProxyImpl proxy = new PersonProxyImpl();
    proxy.setName("Ada");
    proxy.setDescription("Pioneer");
    proxy.setAddress(address);

    PersonEditor editor = new PersonEditor();
    PersonEditorDriver_RfEditorDriver driver = new PersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);
    driver.display(proxy);
    assertEquals("Ada", editor.name.getValue());
    assertEquals("London", editor.address.city.getValue());

    driver.edit(proxy, new FakeContext());
    editor.name.setValue("Grace");
    driver.flush();
    assertEquals("Grace", proxy.getName());
    assertFalse(driver.isDirty());
    assertArrayEquals(
        new String[] {"name", "description", "address.city", "timeSlots"}, driver.getPaths());
  }
}
