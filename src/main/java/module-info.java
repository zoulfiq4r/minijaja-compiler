module fr.ufrst.mlinfo.gl.minijaja {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires org.fxmisc.flowless;
    requires org.fxmisc.richtext;
    requires reactfx;

    exports fr.ufrst.mlinfo.gl.amohamm2.gui;
    exports fr.ufrst.mlinfo.gl.amohamm2.jajacode;
    exports fr.ufrst.mlinfo.gl.amohamm2.memory;
    exports fr.ufrst.mlinfo.gl.amohamm2.semantics;

    opens fr.ufrst.mlinfo.gl.amohamm2.gui to javafx.fxml;
}
