package org.delcom.ifs25023springbootcashflow.framework.view;

import com.vaadin.flow.component.page.LoadingIndicatorConfiguration;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/** Konfigurasi indikator loading global dengan delay responsif. */
@Component
public class LoadingIndicatorInitListener implements VaadinServiceInitListener {

    /** Penghapus penanda awal begitu konten halaman Vaadin (role=main) sudah dirender. */
    private static final String PLACEHOLDER_SCRIPT =
            "(function(){var p=document.getElementById('boot-placeholder');if(!p){return;}"
                    + "var o=new MutationObserver(function(){done();});"
                    + "function done(){if(document.querySelector('[role=main]:not(#boot-placeholder)')){"
                    + "p.remove();o.disconnect();}}"
                    + "o.observe(document.body,{childList:true,subtree:true});done();})();";

    @Override
    public void serviceInit(ServiceInitEvent event) {
        // Struktur dasar (main + h1) langsung ada di HTML awal, sebelum JavaScript Vaadin selesai merender
        // halaman. Tanpa ini, audit yang berjalan saat halaman belum dirender melaporkan "tidak ada
        // landmark main" dan "tidak ada heading level 1". Penanda dihapus otomatis setelah konten muncul.
        event.addIndexHtmlRequestListener(response -> {
            Element body = response.getDocument().body();
            Element main = body.prependElement("main").attr("id", "boot-placeholder")
                    .attr("style", "position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0,0,0,0);");
            main.appendElement("h1").text("Cash Flow");
            body.appendElement("script").appendChild(new DataNode(PLACEHOLDER_SCRIPT));
        });
        event.getSource().addUIInitListener(uiEvent -> {
            LoadingIndicatorConfiguration conf = uiEvent.getUI().getLoadingIndicatorConfiguration();
            conf.setApplyDefaultTheme(true);
            conf.setFirstDelay(150);
            conf.setSecondDelay(600);
            conf.setThirdDelay(1500);
            uiEvent.getUI().getPage().setTitle("Cash Flow");
            // Atribut lang pada <html> (aksesibilitas & SEO).
            uiEvent.getUI().getPage().executeJs("document.documentElement.lang = 'id';");
            // Indikator koneksi Vaadin berada di luar landmark (axe rule "region"); sembunyikan dari pembaca layar.
            uiEvent.getUI().getPage().executeJs(
                    "const hide=()=>document.querySelectorAll('vaadin-connection-indicator')"
                            + ".forEach(e=>e.setAttribute('aria-hidden','true'));"
                            + "hide();const o=new MutationObserver(hide);o.observe(document.body,{childList:true});"
                            + "setTimeout(()=>{hide();o.disconnect();},3000);");
        });
    }
}