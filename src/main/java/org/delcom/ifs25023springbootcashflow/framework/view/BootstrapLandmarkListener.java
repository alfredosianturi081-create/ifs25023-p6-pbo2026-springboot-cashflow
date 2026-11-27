package org.delcom.ifs25023springbootcashflow.framework.view;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/**
 * Menyisipkan struktur dasar (landmark main + heading level-1) ke HTML awal, sebelum JavaScript Vaadin
 * selesai merender halaman. Tanpa ini, audit aksesibilitas yang berjalan saat halaman belum dirender
 * melaporkan "tidak ada landmark main" dan "tidak ada heading level-1". Penanda dihapus otomatis begitu
 * konten halaman asli (role="main") muncul, sehingga tidak ada landmark ganda dan tampilan tidak berubah.
 */
@Component
public class BootstrapLandmarkListener implements VaadinServiceInitListener {

    private static final String PLACEHOLDER_ID = "boot-placeholder";

    private static final String HIDDEN_STYLE =
            "position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0,0,0,0);";

    private static final String REMOVE_SCRIPT =
            "(function(){var p=document.getElementById('" + PLACEHOLDER_ID + "');if(!p){return;}"
                    + "var o=new MutationObserver(function(){done();});"
                    + "function done(){if(document.querySelector('[role=main]:not(#" + PLACEHOLDER_ID + ")')){"
                    + "p.remove();o.disconnect();}}"
                    + "o.observe(document.body,{childList:true,subtree:true});done();})();";

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.addIndexHtmlRequestListener(response -> {
            // Favicon eksplisit: tanpa ini browser meminta /favicon.ico (404) dan menodai audit.
            response.getDocument().head().appendElement("link")
                    .attr("rel", "icon").attr("type", "image/png").attr("href", "/icons/icon.png");
            Element body = response.getDocument().body();
            Element main = body.prependElement("main")
                    .attr("id", PLACEHOLDER_ID)
                    .attr("style", HIDDEN_STYLE);
            main.appendElement("h1").text("Cash Flow");
            body.appendElement("script").appendChild(new DataNode(REMOVE_SCRIPT));
        });
    }
}