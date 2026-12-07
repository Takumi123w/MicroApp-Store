import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.Vector;
import javax.microedition.io.Connector;
import javax.microedition.io.HttpConnection;
import javax.microedition.io.file.FileConnection;
import javax.microedition.io.file.FileSystemRegistry;
import javax.microedition.lcdui.Alert;
import javax.microedition.lcdui.AlertType;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Command;
import javax.microedition.lcdui.CommandListener;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Form;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.ImageItem;
import javax.microedition.lcdui.Item;
import javax.microedition.lcdui.List;
import javax.microedition.lcdui.StringItem;
import javax.microedition.lcdui.TextBox;
import javax.microedition.midlet.MIDlet;
import javax.microedition.rms.RecordStore;
import javax.microedition.lcdui.ChoiceGroup;

public class Midlet extends MIDlet implements CommandListener, Runnable {
    private Display display;
    private StoreCanvas storeCanvas;

    private Command downloadCmd, refreshCmd, backCmd, installCmd, settingsCmd, 
                    selectHereCmd, searchCmd, clearSearchCmd, catCmd;
    
    private String pendingJarUrl = null;
    private String pendingJarName = null;

    private Vector allNames    = new Vector();
    private Vector allUrls     = new Vector();
    private Vector allDescs    = new Vector();
    private Vector allIconUrls = new Vector();
    private Vector allCats = new Vector();
    private Vector filteredCats = new Vector();
    private String currentCategory = "All";
    private Vector allIds      = new Vector();
    private long lastRatingSentTime = 0;
    private Vector filteredNames    = new Vector();
    private Vector filteredUrls     = new Vector();
    private Vector filteredDescs    = new Vector();
    private Vector filteredIconUrls = new Vector();
    private Vector filteredIds      = new Vector();

    private List settingsMenu;
    private String selectedPath  = "";
    private Vector customRepoUrls = new Vector();

    private final String DEFAULT_REPO = "http://kumia.my.id/store.php?action=get_text_apps";
    private final String DEFAULT_REPO_2 = "http://nokiafangit.serv00.net/essentialapps/apps.txt";
    
    private static Vector logBuffer  = new Vector();
    private static final int MAX_LOGS = 100;
    private Command loginCmd;
    private String loggedInUser = "";
    private String loggedInPass = "";

private class StoreCanvas extends Canvas {

    private int scrollY = 0;
    private String title = "MicroApp Store";
    private long lastTapTime = 0;
    private int lastPointerY;
    private final int itemHeight = 35;
    private int selectedIndex = 0;
    private Vector storeIcons = new Vector();
    
    public void loadIcons() {
        storeIcons.removeAllElements();
        for (int i = 0; i < filteredIconUrls.size(); i++) {
            storeIcons.addElement(getBlank());
        }
        final Vector iconUrls = new Vector();
        for (int i = 0; i < filteredIconUrls.size(); i++) {
            iconUrls.addElement(filteredIconUrls.elementAt(i));
        }

        new Thread(new Runnable() {
            public void run() {
                for (int i = 0; i < iconUrls.size(); i++) {
                    String iconUrl = (String) iconUrls.elementAt(i);
                    if (iconUrl != null && iconUrl.length() > 5) {
                        Image img = fetchIcon(iconUrl);
                        if (img != null && i < storeIcons.size()) {
                            storeIcons.setElementAt(img, i);
                            repaint();
                        }
                    }
                }
            }
        }).start();
    }

protected void paint(Graphics g) {
    int w = getWidth();
    int h = getHeight();
    g.setColor(0xFFFFFF);
    g.fillRect(0, 0, w, h);
    g.setColor(0x000088);
    g.fillRect(0, 0, w, 20);
    g.setColor(0xFFFFFF);
    g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
    g.drawString(title, w / 2, 2, Graphics.HCENTER | Graphics.TOP);

    if (selectedIndex == -1) {
        g.setColor(0x0000AA);
        g.fillRect(0, 20, w, 20);
        g.setColor(0xFFFFFF);
    } else {
        g.setColor(0xDDDDDD);
        g.fillRect(0, 20, w, 20);
        g.setColor(0x000000);
    }
    g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
    g.drawString("< Category: " + currentCategory + " >", w / 2, 22, Graphics.HCENTER | Graphics.TOP);

    if (filteredNames.size() == 0) {
        g.setColor(0x000000);
        g.drawString("Loading or Empty...", w / 2, h / 2, Graphics.HCENTER | Graphics.TOP);
        return;
    }

    int listStartY = 40;
    int listAreaH = h - listStartY;
    g.setClip(0, listStartY, w, listAreaH);

    for (int i = 0; i < filteredNames.size(); i++) {
        int y = listStartY + (i * itemHeight) - scrollY;

        if (y + itemHeight > listStartY && y < h) {
            if (i == selectedIndex) {
                g.setColor(0x0000AA);
                g.fillRect(0, y, w, itemHeight);
                g.setColor(0xFFFFFF);
            } else {
                g.setColor(0x000000);
            }

            Image icon = (i < storeIcons.size()) ? (Image) storeIcons.elementAt(i) : null;
            int iconBoxSize = 24;
            int iconY = y + (itemHeight - iconBoxSize) / 2;

            g.setColor(0xEEEEEE);
            g.fillRect(5, iconY, iconBoxSize, iconBoxSize);
            g.setColor(0xCCCCCC);
            g.drawRect(5, iconY, iconBoxSize, iconBoxSize);

            if (icon != null) {
                int imgW = icon.getWidth();
                int imgH = icon.getHeight();
                int drawX = 5 + (iconBoxSize - imgW) / 2;
                int drawY = iconY + (iconBoxSize - imgH) / 2;
                
                int clipY = Math.max(listStartY, iconY);
                int clipH = iconBoxSize - (clipY - iconY);
                if (clipH > 0) {
                    g.setClip(5, clipY, iconBoxSize, clipH);
                    g.drawImage(icon, drawX, drawY, Graphics.LEFT | Graphics.TOP);
                }
                g.setClip(0, listStartY, w, listAreaH);
            }
            int textX = 5 + iconBoxSize + 8;

            if (i == selectedIndex) {
                g.setColor(0xFFFFFF);
            } else {
                g.setColor(0x000000);
            }

            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM));
            g.drawString((String) filteredNames.elementAt(i), textX, y + (itemHeight / 2) - 8, Graphics.LEFT | Graphics.TOP);

            g.setColor(0xDDDDDD);
            g.drawLine(0, y + itemHeight - 1, w, y + itemHeight - 1);
        }
    }

    g.setClip(0, 0, w, h);
}

protected void keyPressed(int keyCode) {
    int action = getGameAction(keyCode);
    int totalItems = filteredNames.size();

    if (action == Canvas.UP || keyCode == Canvas.KEY_NUM2 || keyCode == 50 || keyCode == 116 || keyCode == -1) {
        if (selectedIndex > 0) {
            selectedIndex--;
        } else if (selectedIndex == 0) {
            selectedIndex = -1;
        }
    } else if (action == Canvas.DOWN || keyCode == Canvas.KEY_NUM8 || keyCode == 56 || keyCode == 98 || keyCode == -2) {
        if (selectedIndex == -1) {
            if (totalItems > 0) selectedIndex = 0;
        } else if (selectedIndex < totalItems - 1) {
            selectedIndex++;
        }
    } else if (selectedIndex == -1) {
        if (action == Canvas.LEFT || keyCode == Canvas.KEY_NUM4 || keyCode == -3 || keyCode == 102 || keyCode == 52) {
            cycleCategory(-1);
            return;
        } else if (action == Canvas.RIGHT || keyCode == Canvas.KEY_NUM6 || keyCode == -4 || keyCode == 104 || keyCode == 54) {
            cycleCategory(1);
            return;
        } else if (keyCode == Canvas.KEY_NUM5 || action == Canvas.FIRE || keyCode == -5 || keyCode == 53 || keyCode == 103 || keyCode == -10 || keyCode == 10) {
            showCategoryMenu();
            return;
        }
    } else if (selectedIndex >= 0) {
        if (keyCode == Canvas.KEY_NUM5 || action == Canvas.FIRE || keyCode == -5 || keyCode == 53 || keyCode == 103 || keyCode == -10 || keyCode == 10) {
            showDescription(selectedIndex);
        }
    }

    if (selectedIndex == -1) {
        scrollY = 0;
    } else {
        int visibleHeight = getHeight() - 40;
        int itemTop = selectedIndex * itemHeight;
        int itemBottom = itemTop + itemHeight;

        if (itemTop < scrollY) {
            scrollY = itemTop;
        } else if (itemBottom > scrollY + visibleHeight) {
            scrollY = itemBottom - visibleHeight;
        }
    }

    repaint();
}

public void resetScroll() { 
    scrollY = 0; 
    selectedIndex = -1;
    repaint(); 
}

    protected void pointerPressed(int x, int y) {
        long currentTime = System.currentTimeMillis();
        lastPointerY = y;

        if (y >= 20 && y < 40) {
            showCategoryMenu();
            return;
        }

        int listStartY = 40;
        if (y >= listStartY) {
            int tappedIndex = (y - listStartY + scrollY) / itemHeight;

            if (tappedIndex >= 0 && tappedIndex < filteredNames.size()) {
                if (tappedIndex == selectedIndex && (currentTime - lastTapTime < 500)) {
                    showDescription(tappedIndex);
                } else {
                    selectedIndex = tappedIndex;
                }
                lastTapTime = currentTime;
            }
        }
        repaint();
    }

    protected void pointerDragged(int x, int y) {
        int listStartY = 40;
        int viewHeight = getHeight() - listStartY;

        int deltaY = lastPointerY - y;
        scrollY += deltaY;

        int maxScroll = Math.max(0, (filteredNames.size() * itemHeight) - viewHeight);
        if (scrollY < 0) scrollY = 0;
        if (scrollY > maxScroll) scrollY = maxScroll;

        lastPointerY = y;
        repaint();
    }

    public void setTitle(String t) { this.title = t; repaint(); }
    public int getSelectedIndex() { return selectedIndex; }
}

private void cycleCategory(int dir) {
    Vector cats = new Vector();
    cats.addElement("All");
    for (int i = 0; i < allCats.size(); i++) {
        String c = (String) allCats.elementAt(i);
        if (!cats.contains(c)) {
            cats.addElement(c);
        }
    }
    int idx = 0;
    for (int i = 0; i < cats.size(); i++) {
        if (((String) cats.elementAt(i)).equals(currentCategory)) {
            idx = i;
            break;
        }
    }
    idx += dir;
    if (idx < 0) idx = cats.size() - 1;
    if (idx >= cats.size()) idx = 0;
    currentCategory = (String) cats.elementAt(idx);
    updateDisplay(null);
}

private void saveLoginData() {
        try {
            RecordStore rs = RecordStore.openRecordStore("LoginData", true);
            String dataStr = loggedInUser + "|" + loggedInPass;
            byte[] data = dataStr.getBytes();
            if (rs.getNumRecords() > 0) {
                rs.setRecord(1, data, 0, data.length);
            } else {
                rs.addRecord(data, 0, data.length);
            }
            rs.closeRecordStore();
        } catch (Exception e) {
            log("saveLoginData Exception: " + e.getMessage());
        }
    }

    private void loadLoginData() {
        try {
            RecordStore rs = RecordStore.openRecordStore("LoginData", true);
            if (rs.getNumRecords() > 0) {
                String raw = new String(rs.getRecord(1)).trim();
                int sep = raw.indexOf('|');
                if (sep != -1) {
                    loggedInUser = raw.substring(0, sep);
                    loggedInPass = raw.substring(sep + 1);
                }
            }
            rs.closeRecordStore();
        } catch (Exception e) {
            log("loadLoginData Exception: " + e.getMessage());
        }
    }

    private class DownloadRunnable implements Runnable {
        private final String url, name;
        DownloadRunnable(String url, String name) { this.url = url; this.name = name; }
        public void run() { saveJarToPhone(url, name); }
    }

    private class IconRunnable implements Runnable {
        private final String iconUrl;
        private final Form target;
        IconRunnable(String iconUrl, Form target) { this.iconUrl = iconUrl; this.target = target; }
        public void run() {
            Image icon = fetchIcon(iconUrl);
            if (icon != null) {
                try { target.insert(0, new ImageItem(null, icon, ImageItem.LAYOUT_CENTER, "Icon")); } 
                catch (Exception e) { log("Icon UI ERR: " + e.getMessage()); }
            }
        }
    }

    private class DetailListener implements CommandListener {
        private final String url, name;
        DetailListener(String url, String name) { this.url = url; this.name = name; }
        public void commandAction(Command c, Displayable d) {
            if (c == backCmd) display.setCurrent(storeCanvas);
            else if (c == installCmd) new Thread(new DownloadRunnable(url, name)).start();
        }
    }

    private class SearchListener implements CommandListener {
        private final TextBox box; private final Command okCmd;
        SearchListener(TextBox box, Command okCmd) { this.box = box; this.okCmd = okCmd; }
        public void commandAction(Command c, Displayable d) {
            if (c == okCmd) updateDisplay(box.getString());
            else display.setCurrent(storeCanvas);
        }
    }

private class RepoInputListener implements CommandListener {
        private final TextBox box;
        private final Command saveCmd;
        private final int editIndex;
        private final boolean isStartup;

        RepoInputListener(TextBox box, Command saveCmd, int editIndex, boolean isStartup) {
            this.box = box;
            this.saveCmd = saveCmd;
            this.editIndex = editIndex;
            this.isStartup = isStartup;
        }

        public void commandAction(Command c, Displayable d) {
            if (c == saveCmd) {
                String url = box.getString().trim();
                if (url.length() > 0) {
                    if (editIndex >= 0 && editIndex < customRepoUrls.size()) {
                        customRepoUrls.setElementAt(url, editIndex);
                    } else {
                        customRepoUrls.addElement(url);
                    }
                    saveSettings();
                }
            }
            showRepoListCanvas(isStartup);
        }
    }

private class RepoListCanvas extends Canvas implements CommandListener {
        private int selectedIndex = 0;
        private int scrollY = 0;
        private final int itemHeight = 35;
        private final boolean isStartup;
        private final Command openStoreCmd = new Command("Open Store", Command.OK, 1);
        private final Command addCmd = new Command("Add Repo", Command.SCREEN, 2);
        private final Command editCmd = new Command("Edit Repo", Command.ITEM, 1);
        private final Command deleteCmd = new Command("Delete Repo", Command.ITEM, 2);

        public RepoListCanvas(boolean isStartup) {
            this.isStartup = isStartup;
            if (isStartup) {
                this.addCommand(openStoreCmd);
            } else {
                this.addCommand(new Command("Select", Command.OK, 1));
            }
            this.addCommand(addCmd);
            this.addCommand(editCmd);
            this.addCommand(deleteCmd);
            if (!isStartup) {
                this.addCommand(backCmd);
            }
            this.setCommandListener(this);
        }

protected void paint(Graphics g) {
    int w = getWidth();
    int h = getHeight();

    g.setColor(0xFFFFFF);
    g.fillRect(0, 0, w, h);

    g.setColor(0x000088);
    g.fillRect(0, 0, w, 20);
    g.setColor(0xFFFFFF);
    g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
    g.drawString("Repositories", w / 2, 2, Graphics.HCENTER | Graphics.TOP);
    int totalItems = customRepoUrls.size() + 2; 
    int listStartY = 20;
    int listAreaH = h - listStartY;

    g.setClip(0, listStartY, w, listAreaH);

    for (int i = 0; i < totalItems; i++) {
        int y = listStartY + (i * itemHeight) - scrollY;

        if (y + itemHeight > listStartY && y < h) {
            if (i == selectedIndex) {
                g.setColor(0x0000AA);
                g.fillRect(0, y, w, itemHeight);
                g.setColor(0xFFFFFF);
            } else {
                g.setColor(0x000000);
            }

            String label;
            if (i == 0) {
                label = "[Default] " + DEFAULT_REPO;
            } else if (i == 1) {
                label = "[Default] " + DEFAULT_REPO_2;
            } else {
                label = (String) customRepoUrls.elementAt(i - 2);
            }

            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
            g.drawString(label, 5, y + (itemHeight / 2) - 6, Graphics.LEFT | Graphics.TOP);

            g.setColor(0xDDDDDD);
            g.drawLine(0, y + itemHeight - 1, w, y + itemHeight - 1);
        }
    }

    g.setClip(0, 0, w, h);
}

        protected void keyPressed(int keyCode) {
            int action = getGameAction(keyCode);
            int totalItems = customRepoUrls.size() + 2;

            if (action == Canvas.UP || keyCode == Canvas.KEY_NUM2 || keyCode == 50 || keyCode == -1) {
                if (selectedIndex > 0) selectedIndex--;
            } else if (action == Canvas.DOWN || keyCode == Canvas.KEY_NUM8 || keyCode == 56 || keyCode == -2) {
                if (selectedIndex < totalItems - 1) selectedIndex++;
            }

            int visibleHeight = getHeight() - 20;
            int itemTop = selectedIndex * itemHeight;
            int itemBottom = itemTop + itemHeight;

            if (itemTop < scrollY) scrollY = itemTop;
            else if (itemBottom > scrollY + visibleHeight) scrollY = itemBottom - visibleHeight;

            repaint();
        }

        protected void pointerPressed(int x, int y) {
            if (y >= 20) {
                int tappedIndex = (y - 20 + scrollY) / itemHeight;
                int totalItems = customRepoUrls.size() + 2;
                if (tappedIndex >= 0 && tappedIndex < totalItems) {
                    selectedIndex = tappedIndex;
                    repaint();
                }
            }
        }

        public void commandAction(Command c, Displayable d) {
            if (c == addCmd) {
                showRepoEditor(-1, isStartup);
            } else if (c == editCmd) {
    if (selectedIndex >= 2) {
        showRepoEditor(selectedIndex - 2, isStartup);
    }
} else if (c == deleteCmd) {
    if (selectedIndex >= 2) {
        customRepoUrls.removeElementAt(selectedIndex - 2);
        if (selectedIndex >= customRepoUrls.size() + 2) {
            selectedIndex = customRepoUrls.size() + 1;
        }
        saveSettings();
        repaint();
    }
} else if (c == openStoreCmd || c == backCmd) {
                if (isStartup) {
                    display.setCurrent(storeCanvas);
                    new Thread(Midlet.this).start();
                } else {
                    display.setCurrent(settingsMenu);
                }
            }
        }
    }

    public Midlet() {
        log("Init: Starting Constructor");
        loadSettings();
        loadLoginData();
        validateRoot();
        this.display = Display.getDisplay(this);
        this.storeCanvas = new StoreCanvas();

        this.settingsCmd    = new Command("Settings",      Command.SCREEN, 5);
        this.downloadCmd    = new Command("Details",       Command.ITEM,   1);
        this.refreshCmd     = new Command("Refresh",       Command.SCREEN, 4);
        this.searchCmd      = new Command("Search",        Command.SCREEN, 1);
        this.clearSearchCmd = new Command("Clear Search",  Command.SCREEN, 2);
        this.backCmd        = new Command("Back",          Command.BACK,   2);
        this.installCmd     = new Command("Download",      Command.OK,     1);
        this.selectHereCmd  = new Command("Select Here",   Command.OK,     1);
        this.loginCmd       = new Command("Login",         Command.SCREEN, 6);
        
        this.storeCanvas.addCommand(searchCmd);
        this.storeCanvas.addCommand(downloadCmd);
        this.storeCanvas.addCommand(refreshCmd);
        this.storeCanvas.addCommand(settingsCmd);
        this.storeCanvas.addCommand(loginCmd);
        this.storeCanvas.setCommandListener(this);
    }

    protected void startApp() { 
        log("Lifecycle: startApp"); 
        showRepoListCanvas(true); 
    }
    protected void pauseApp() {}
    protected void destroyApp(boolean u) {}

public void run() {
        log("Thread: Fetching data...");
        allNames.removeAllElements(); allUrls.removeAllElements(); 
        allDescs.removeAllElements(); allIconUrls.removeAllElements();
        allCats.removeAllElements();  allIds.removeAllElements();
        
        fetchRawData(DEFAULT_REPO);
fetchRawData(DEFAULT_REPO_2);
for (int i = 0; i < customRepoUrls.size(); i++) {
    String url = (String) customRepoUrls.elementAt(i);
    if (url != null && url.length() > 5) {
        fetchRawData(url);
    }
}
        updateDisplay(null);
    }

private void fetchRawData(String targetUrl) {
    HttpConnection hc = null; InputStream is = null;
    try {
        hc = (HttpConnection) Connector.open(targetUrl);
        hc.setRequestProperty("User-Agent", "Nokia6300/2.0 (05.50)");
        is = hc.openInputStream();
        StringBuffer sb = new StringBuffer(); int ch;
        while ((ch = is.read()) != -1) sb.append((char) ch);
        String data = sb.toString();
        if (data.indexOf("<rss") != -1 || data.indexOf("<item>") != -1 || data.indexOf("<item ") != -1) {
            parseRss(data);
        } else {
            parseList(data);
        }
    } catch (Exception e) { log("ERR: Fetch failed: " + e.getMessage()); }
    finally { cleanup(hc, is, null, null); }
}

private void parseRss(String data) {
    int pos = 0;
    while (true) {
        int s = data.indexOf("<item", pos);
        if (s == -1) break;
        int e = data.indexOf("</item>", s);
        if (e == -1) break;
        String item = data.substring(s, e);
        pos = e + 7;

        String name = rssTag(item, "title");
        String link = rssAttr(item, "enclosure", "url");
        if (link.length() == 0) link = rssTag(item, "link");
        if (name.length() == 0 || link.length() == 0) continue;
        if (link.toLowerCase().indexOf(".apk") != -1) continue;

        String icon = rssAttr(item, "media:thumbnail", "url");
        if (icon.length() == 0) icon = rssAttr(item, "media:content", "url");

        String desc = stripTags(rssTag(item, "description"));
        if (desc.length() == 0) desc = "No description.";

        String cat = rssTag(item, "category");
        if (cat.length() == 0) cat = "General";

        String id = rssTag(item, "guid");
        if (id.length() == 0) id = String.valueOf(Math.abs((name + link).hashCode()));

        if (!allNames.contains(name)) {
            allNames.addElement(name);
            allUrls.addElement(link);
            allDescs.addElement(desc);
            allIconUrls.addElement(icon);
            allCats.addElement(cat);
            allIds.addElement(id);
        }
    }
}

private String rssTag(String src, String tag) {
    int s = src.indexOf("<" + tag);
    if (s == -1) return "";
    int gt = src.indexOf('>', s);
    if (gt == -1) return "";
    if (src.charAt(gt - 1) == '/') return "";
    int e = src.indexOf("</" + tag + ">", gt);
    if (e == -1) return "";
    String v = src.substring(gt + 1, e).trim();
    if (v.startsWith("<![CDATA[")) {
    v = v.substring(9);
    int c = -1, p = 0, i;
    while ((i = v.indexOf("]]>", p)) != -1) { c = i; p = i + 1; }
    if (c != -1) v = v.substring(0, c);
}
    return rssUnescape(v.trim());
}

private String rssAttr(String src, String tag, String attr) {
    int s = src.indexOf("<" + tag + " ");
    if (s == -1) return "";
    int gt = src.indexOf('>', s);
    if (gt == -1) return "";
    String t = src.substring(s, gt);
    int a = t.indexOf(attr + "=");
    if (a == -1) return "";
    a += attr.length() + 1;
    if (a >= t.length()) return "";
    char q = t.charAt(a);
    if (q != '"' && q != '\'') return "";
    int e = t.indexOf(q, a + 1);
    if (e == -1) return "";
    return rssUnescape(t.substring(a + 1, e).trim());
}

private String stripTags(String input) {
    StringBuffer sb = new StringBuffer();
    boolean inTag = false;
    for (int i = 0; i < input.length(); i++) {
        char c = input.charAt(i);
        if (c == '<') inTag = true;
        else if (c == '>') inTag = false;
        else if (!inTag) sb.append(c);
    }
    return sb.toString().trim();
}

private String rssUnescape(String s) {
    String[] from = { "&lt;", "&gt;", "&quot;", "&apos;", "&#39;", "&amp;" };
    String[] to   = { "<", ">", "\"", "'", "'", "&" };
    for (int k = 0; k < from.length; k++) {
        StringBuffer sb = new StringBuffer();
        int p = 0, i;
        while ((i = s.indexOf(from[k], p)) != -1) {
            sb.append(s.substring(p, i)).append(to[k]);
            p = i + from[k].length();
        }
        sb.append(s.substring(p));
        s = sb.toString();
    }
    return s;
}

private void parseList(String data) {
    int start = 0, end;
    while ((end = data.indexOf('\n', start)) != -1) {
        String line = data.substring(start, end).trim();

        if (line.length() > 0 && line.indexOf('|') != -1) {

            Vector parts = new Vector();
            int pStart = 0, pEnd;
            while ((pEnd = line.indexOf('|', pStart)) != -1) {
                parts.addElement(line.substring(pStart, pEnd).trim());
                pStart = pEnd + 1;
            }
            parts.addElement(line.substring(pStart).trim()); 

            if (parts.size() >= 2) {
                String name    = (String) parts.elementAt(0);
                String jarUrl  = (String) parts.elementAt(1);

                if (jarUrl.toLowerCase().indexOf(".apk") == -1) {
                    String iconUrl = (parts.size() > 2) ? (String) parts.elementAt(2) : "";

                String desc    = (parts.size() > 3) ? (String) parts.elementAt(3) : "No description.";

                String cat = "General"; 
                
                String realId = "";
                if (parts.size() >= 7) {
                    realId = ((String) parts.elementAt(6)).trim();
                } else {
                    realId = String.valueOf(Math.abs((name + jarUrl).hashCode())); 
                }

                for (int i = 4; i < parts.size(); i++) {
                    String p = (String) parts.elementAt(i);
                    if (p.length() > 0) {

                        boolean hasLetters = false;
                        for (int j = 0; j < p.length(); j++) {
                            char c = p.charAt(j);
                            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                                hasLetters = true;
                                break;
                            }
                        }

                        if (hasLetters) {
                            cat = p;
                            break; 
                        }
                    }
                }

                    jarUrl = jarUrl;
                    iconUrl = iconUrl;

                if (!allNames.contains(name)) {
                            allNames.addElement(name);
                            allUrls.addElement(jarUrl);
                            allDescs.addElement(desc);
                            allIconUrls.addElement(iconUrl);
                            allCats.addElement(cat); 
                            allIds.addElement(realId);
                        }
                    }
                  }
                }
        start = end + 1;
    }
}

private void showCategoryMenu() {
    List catMenu = new List("Categories", List.IMPLICIT);
    catMenu.append("All", null);

    Vector uniqueCats = new Vector();
    for (int i = 0; i < allCats.size(); i++) {
        String c = (String) allCats.elementAt(i);
        if (!uniqueCats.contains(c)) {
            uniqueCats.addElement(c);
            catMenu.append(c, null);
        }
    }

    catMenu.addCommand(backCmd);
    catMenu.setCommandListener(this);
    display.setCurrent(catMenu);
}

private void updateDisplay(String query) {
    storeCanvas.setTitle((query == null) ? "Store: " + currentCategory : "Search: " + query);
    if (query != null) storeCanvas.addCommand(clearSearchCmd);
    else storeCanvas.removeCommand(clearSearchCmd);

    filteredNames.removeAllElements(); 
    filteredUrls.removeAllElements(); 
    filteredDescs.removeAllElements(); 
    filteredIconUrls.removeAllElements();
    filteredIds.removeAllElements();

    for (int i = 0; i < allNames.size(); i++) {
        String name = (String) allNames.elementAt(i);
        String category = (String) allCats.elementAt(i);

        boolean matchesCat = currentCategory.equals("All") || category.equals(currentCategory);
        boolean matchesSearch = (query == null) || name.toLowerCase().indexOf(query.toLowerCase()) != -1;

        if (matchesCat && matchesSearch) {
            filteredNames.addElement(name);
            filteredUrls.addElement(allUrls.elementAt(i));
            filteredDescs.addElement(allDescs.elementAt(i));
            filteredIconUrls.addElement(allIconUrls.elementAt(i));
            filteredIds.addElement(allIds.elementAt(i));
        }
    }
    storeCanvas.resetScroll();
    storeCanvas.loadIcons();
    display.setCurrent(storeCanvas);
}

private class DetailCanvas extends Canvas implements CommandListener {
    private String name, url, appId;
    private Image icon;
    private boolean isSending = false;
    private Vector wrappedLines = new Vector();
    private Vector commentLines = new Vector();
    private int scrollY = 0;
    private int selectedButton = 0;
    private int starsY = 0;
    private int userRating = 0;
    private final int footerHeight = 30;
    private final int fontHeight;
    private boolean isCalculating = true;
    private boolean loadingComments = true;
    private boolean loadingRating = true;
    private int lastPointerY;
    private boolean alreadyVoted = false;
    private String communityRating = "0.0";
    private String communityVotes = "0";
    private final Command rateCmd = new Command("Rate", Command.SCREEN, 2);
    private final Command commentCmd = new Command("Add Comment", Command.SCREEN, 3);
    private final Command selectCmd = new Command("Select", Command.ITEM, 1);
    private int starsContentY = 0;
    private Vector commentImages = new Vector();
    DetailCanvas(final String name, final String desc, final String url, final String iconUrl, final String realAppId) {
        this.name = name;
        this.url = url;

        String cleanName = name.trim();
        String cleanUrl = url;
        if (url.indexOf("url=") != -1) {
            cleanUrl = url.substring(url.indexOf("url=") + 4);
        }
        cleanUrl = cleanUrl.trim();
        this.addCommand(rateCmd);
        this.appId = realAppId;

        this.alreadyVoted = checkLocalVote(appId);
        if (alreadyVoted) {
            this.userRating = getSavedRating(appId);
        }

        this.addCommand(selectCmd);
        this.addCommand(backCmd);
        this.addCommand(commentCmd);
        if (!alreadyVoted) {
            this.addCommand(rateCmd);
        }
        this.setCommandListener(this);

        final Font f = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        this.fontHeight = f.getHeight();

        new Thread(new Runnable() {
            public void run() {
                log("Init thread: wrapping text");
                wrapText(desc, getWidth() - 10, f, wrappedLines);

                log("Init thread: fetching icon");
if (iconUrl != null && iconUrl.length() > 10) {
    icon = fetchIcon(iconUrl);
} else {
    icon = getBlank();
}

                isCalculating = false;
                log("Init thread: done calculating, repainting");
                repaint();

                log("Init thread: fetching comments");
                fetchComments();

                log("Init thread: fetching community rating");
                fetchCommunityRating();

                log("Init thread: all done");
            }
        }).start();
    }

    private String stripHTML(String input) {
        if (input.indexOf("<") == -1) return input;
        StringBuffer sb = new StringBuffer();
        boolean inTag = false;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '<') inTag = true;
            else if (c == '>') inTag = false;
            else if (!inTag) sb.append(c);
        }
        return sb.toString().trim();
    }

private void fetchCommunityRating() {
    new Thread(new Runnable() {
        public void run() {
            HttpConnection hc = null; InputStream is = null;
            try {
                String rawTarget = "http://kumia.my.id/store_comments.php?action=get_rating&app_id=" + appId;
                String target = rawTarget;
                log("fetchCommunityRating: connecting to " + target);
                hc = (HttpConnection) Connector.open(target);
                hc.setRequestProperty("User-Agent", "Nokia6300/2.0 (05.50)");

                int responseCode = hc.getResponseCode();
                log("fetchCommunityRating: response code = " + responseCode);

                if (responseCode == 200) {
                    is = hc.openInputStream();
                    StringBuffer sb = new StringBuffer();
                    int ch;
                    while ((ch = is.read()) != -1) sb.append((char) ch);

                    String rawResponse = sb.toString();
                    log("fetchCommunityRating: raw response = " + rawResponse);

                    String cleanRes = stripHTML(rawResponse);
                    log("fetchCommunityRating: stripped = " + cleanRes);

                    int pipe = cleanRes.indexOf('|');
                    if (pipe != -1) {
                        communityRating = cleanRes.substring(0, pipe).trim();
                        communityVotes = cleanRes.substring(pipe + 1).trim();
                        log("fetchCommunityRating: rating=" + communityRating + " votes=" + communityVotes);
                    } else {
                        log("fetchCommunityRating: pipe not found in response");
                        communityRating = "?";
                    }
                } else {
                    log("fetchCommunityRating: unexpected response code " + responseCode);
                    communityRating = "Err";
                }
            } catch (Exception e) {
                communityRating = "Err";
                log("fetchCommunityRating: exception = " + e.getMessage());
            } finally {
                loadingRating = false;
                cleanup(hc, is, null, null);
                log("fetchCommunityRating: done, loadingRating=false");
                repaint();
            }
        }
    }).start();
}

private void showVoteForm() {
    if (loggedInUser.length() == 0) {
        Alert a = new Alert("Login Required", "Please login from the main menu first to rate apps.", null, AlertType.WARNING);
        a.setTimeout(2500);
        display.setCurrent(a, this);
        return;
    }
    if (isSending) return;
    final Form f = new Form(alreadyVoted ? "Edit Rating" : "Rate App");

    final ChoiceGroup cg = new ChoiceGroup("Your Rating:", ChoiceGroup.EXCLUSIVE);
    cg.append("1 Star", null);
    cg.append("2 Stars", null);
    cg.append("3 Stars", null);
    cg.append("4 Stars", null);
    cg.append("5 Stars", null);

    if (alreadyVoted) {
        cg.setSelectedIndex(userRating, true);
    }

    f.append(cg);

    final Command saveCmd = new Command("Save", Command.OK, 1);
    final Command cancelCmd = new Command("Cancel", Command.CANCEL, 2);
    f.addCommand(saveCmd);
    f.addCommand(cancelCmd);

    f.setCommandListener(new CommandListener() {
        public void commandAction(Command c, Displayable d) {
            if (c == saveCmd) {
                int newScore = cg.getSelectedIndex();
                userRating = newScore;
                alreadyVoted = true;
                sendRating(newScore);
            }
            display.setCurrent(DetailCanvas.this);
        }
    });

    display.setCurrent(f);
}

private void sendRating(final int stars) {
    long now = System.currentTimeMillis();
    if (isSending) return;
    if (now - lastRatingSentTime < 5000) {
        log("sendRating: throttled, too soon");
        return;
    }
    lastRatingSentTime = now;
    isSending = true;
    alreadyVoted = true;
    userRating = stars;
    saveVoteLocally(appId, stars + 1);
    repaint();

    new Thread(new Runnable() {
        public void run() {
            HttpConnection hc = null; OutputStream os = null;
            try {
                String target = "http://kumia.my.id/store_comments.php?action=rate&app_id=" + appId;
                log("sendRating: connecting to " + target);
                hc = (HttpConnection) Connector.open(target);
                hc.setRequestMethod(HttpConnection.POST);
                hc.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                hc.setRequestProperty("User-Agent", "Nokia6300/2.0 (05.50)");

                String postData = "username=" + urlEncode(loggedInUser) + 
                                  "&password=" + urlEncode(loggedInPass) + 
                                  "&rating=" + (stars + 1);

                byte[] postBytes = postData.getBytes();
                hc.setRequestProperty("Content-Length", Integer.toString(postBytes.length));

                os = hc.openOutputStream();
                os.write(postBytes);
                os.flush();

                int responseCode = hc.getResponseCode();
                log("sendRating: response code = " + responseCode);
                if (responseCode == 200) {
                    fetchCommunityRating();
                }
            } catch (Exception e) {
                log("sendRating exception = " + e.getMessage());
            } finally {
                isSending = false;
                cleanup(hc, null, null, os);
            }
        }
    }).start();
}

    private String getMD5(String input) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
            byte[] data = input.getBytes();
            md.update(data, 0, data.length);
            byte[] res = new byte[16];
            md.digest(res, 0, 16);
            StringBuffer sb = new StringBuffer();
            for (int i = 0; i < res.length; i++) {
                String hex = Integer.toHexString(res[i] & 0xFF);
                if (hex.length() == 1) sb.append('0');
                sb.append(hex);
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    private boolean checkLocalVote(String appId) {
        RecordStore rs = null;
        try {
            String rsName = "v_" + appId.substring(0, 20);
            rs = RecordStore.openRecordStore(rsName, false);
            return rs.getNumRecords() > 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (rs != null) try { rs.closeRecordStore(); } catch (Exception e) {}
        }
    }

    private int getSavedRating(String appId) {
        RecordStore rs = null;
        try {
            String rsName = "v_" + appId.substring(0, 20);
            rs = RecordStore.openRecordStore(rsName, false);
            byte[] b = rs.getRecord(1);
            return b[0];
        } catch (Exception e) {
            return 0;
        } finally {
            if (rs != null) try { rs.closeRecordStore(); } catch (Exception e) {}
        }
    }

    private void saveVoteLocally(String appId, int stars) {
        RecordStore rs = null;
        try {
            String rsName = "v_" + appId.substring(0, 20);
            rs = RecordStore.openRecordStore(rsName, true);
            byte[] b = new byte[]{(byte) stars};
            if (rs.getNumRecords() == 0) {
                rs.addRecord(b, 0, b.length);
            } else {
                rs.setRecord(1, b, 0, b.length);
            }
        } catch (Exception e) {
            log("saveVoteLocally: exception = " + e.getMessage());
        } finally {
            if (rs != null) try { rs.closeRecordStore(); } catch (Exception e) {}
        }
    }

    private void fetchComments() {
        HttpConnection hc = null; InputStream is = null;
        try {
            String target = "http://kumia.my.id/store_comments.php?action=get&app_id=" + appId;
            String fullUrl = target;
            log("fetchComments: connecting to " + fullUrl);
            hc = (HttpConnection) Connector.open(fullUrl);
            hc.setRequestProperty("User-Agent", "Nokia6300/2.0 (05.50)");
            int responseCode = hc.getResponseCode();
            log("fetchComments: response code = " + responseCode);
            if (responseCode == 200) {
                is = hc.openInputStream();
                StringBuffer sb = new StringBuffer();
                int ch;
                while ((ch = is.read()) != -1) sb.append((char) ch);
                String raw = sb.toString();
                log("fetchComments: raw = " + raw);
                parseComments(raw);
            } else {
                log("fetchComments: unexpected response code " + responseCode);
            }
        } catch (Exception e) {
            log("fetchComments: exception = " + e.getMessage());
        } finally {
            loadingComments = false;
            cleanup(hc, is, null, null);
            log("fetchComments: done, loadingComments=false");
            repaint();
        }
    }

private void parseComments(String data) {
    commentLines.removeAllElements();
    commentImages.removeAllElements();
    
    if (data == null || data.indexOf("EMPTY|") != -1) {
        log("parseComments: comments empty");
        commentLines.addElement("No comments yet.");
        commentImages.addElement(null);
        return;
    }
    
    if (data.indexOf("ERROR|") != -1) {
        log("parseComments: error response loading comments");
        commentLines.addElement("Failed to load comments.");
        commentImages.addElement(null);
        return;
    }

    int start = 0, end;
    while ((end = data.indexOf('\n', start)) != -1) {
        String line = data.substring(start, end).trim();
        
        if (line.length() > 0) {
            int firstPipe = line.indexOf('|');
            int secondPipe = (firstPipe != -1) ? line.indexOf('|', firstPipe + 1) : -1;
            if (firstPipe != -1 && secondPipe != -1) {
                String uname = line.substring(0, firstPipe);
                String date = line.substring(firstPipe + 1, secondPipe);
                String cmt = line.substring(secondPipe + 1).trim();
                
                commentLines.addElement("[B]" + uname + " (" + date + "):");
                commentImages.addElement(null);

                String lowerCmt = cmt.toLowerCase();
                if ((lowerCmt.startsWith("http://") || lowerCmt.startsWith("https://")) && 
                    (lowerCmt.indexOf(".jpg") != -1 || lowerCmt.indexOf(".jpeg") != -1 || lowerCmt.indexOf(".png") != -1 || lowerCmt.indexOf(".gif") != -1 || lowerCmt.indexOf(".webp") != -1)) {
                    String imgUrl = "http://kumia.my.id/compress.php?url=" + urlEncode(cmt);
                    log("parseComments: detected image link, wrapped with proxy -> " + imgUrl);
                    commentLines.addElement(imgUrl);
                    commentImages.addElement("LOADING");
                } else {
                    commentLines.addElement(cmt);
                    commentImages.addElement(null);
                }
                
                commentLines.addElement(" ");
                commentImages.addElement(null);
            }
        }
        start = end + 1;
    }
    fetchCommentImages();
}

private void fetchCommentImages() {
    log("fetchCommentImages: scanning lines for proxy image URLs");
    for (int i = 0; i < commentLines.size(); i++) {
        String line = (String) commentLines.elementAt(i);
        if (line.startsWith("http://kumia.my.id/compress.php?url=")) {
            final int index = i;
            final String imgUrl = line;
            log("fetchCommentImages: starting fetch thread for index " + index + ", url: " + imgUrl);
            new Thread(new Runnable() {
                public void run() {
                    Image img = fetchIcon(imgUrl);
                    if (img != null) {
                        log("fetchCommentImages: success loading image at index " + index);
                        commentImages.setElementAt(img, index);
                        repaint();
                    } else {
                        log("fetchCommentImages: failed loading image at index " + index);
                        commentImages.setElementAt(null, index);
                        commentLines.setElementAt("[Image load failed]", index);
                        repaint();
                    }
                }
            }).start();
        }
    }
}

    private void wrapText(String text, int maxWidth, Font f, Vector targetVector) {
        if (text == null) return;
        targetVector.removeAllElements();
        int start = 0, len = text.length();
        while (start < len) {
            int end = start + 1;
            while (end <= len && f.substringWidth(text, start, end - start) <= maxWidth) end++;
            end--;
            if (end < len) {
                int lastSpace = text.lastIndexOf(' ', end);
                if (lastSpace > start) end = lastSpace;
            }
            targetVector.addElement(text.substring(start, end).trim());
            start = end + 1;
        }
    }

    private String urlEncode(String s) {
        StringBuffer sbuf = new StringBuffer();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')) {
                sbuf.append(ch);
            } else {
                sbuf.append('%');
                String hex = Integer.toHexString(ch).toUpperCase();
                if (hex.length() == 1) sbuf.append('0');
                sbuf.append(hex);
            }
        }
        return sbuf.toString();
    }

protected void paint(Graphics g) {
    int w = getWidth();
    int h = getHeight();
    int mainH = h - footerHeight;
    g.setColor(0xFFFFFF);
    g.fillRect(0, 0, w, h);
    if (isCalculating) {
        g.setColor(0);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        g.drawString("Loading...", w / 2, h / 2, Graphics.HCENTER | Graphics.TOP);
        return;
    }
    g.setClip(0, 0, w, mainH);
    int curY = 10 - scrollY;
    if (icon != null) {
        int boxW = 32;
        int boxH = 32;
        int boxX = (w - boxW) / 2;
        
        g.setColor(0xEEEEEE);
        g.fillRect(boxX, curY, boxW, boxH);
        g.setColor(0xCCCCCC);
        g.drawRect(boxX, curY, boxW, boxH);
        
        int imgW = icon.getWidth();
        int imgH = icon.getHeight();
        int drawX = boxX + (boxW - imgW) / 2;
        int drawY = curY + (boxH - imgH) / 2;
        
        g.setClip(boxX, curY, boxW, boxH);
        g.drawImage(icon, drawX, drawY, Graphics.LEFT | Graphics.TOP);
        g.setClip(0, 0, w, mainH);
        
        curY += boxH + 10;
    }
    int titleFontSize = (w > 240) ? Font.SIZE_MEDIUM : Font.SIZE_SMALL;
    Font tFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, titleFontSize);
    g.setFont(tFont);
    g.setColor(0);
    g.drawString(this.name, w / 2, curY, Graphics.HCENTER | Graphics.TOP);
    curY += tFont.getHeight() + 10;
    g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
    for (int i = 0; i < wrappedLines.size(); i++) {
        g.drawString((String) wrappedLines.elementAt(i), 5, curY, Graphics.LEFT | Graphics.TOP);
        curY += fontHeight;
    }
    g.setColor(0x000000);
    String communityText = loadingRating ? "Community: Loading..." : "Community: " + communityRating + "/5 (" + communityVotes + " votes)";
    g.drawString(communityText, 10, curY, Graphics.LEFT | Graphics.TOP);
    curY += fontHeight;
    g.setColor(alreadyVoted ? 0x00AA00 : 0x000000);
    String status = alreadyVoted ? "Your Vote: " + (userRating + 1) : "Not rated yet";
    g.drawString(status, 10, curY, Graphics.LEFT | Graphics.TOP);
    curY += fontHeight + 5;

    starsContentY = curY + scrollY;
    starsY = curY; 

    for (int i = 1; i <= 5; i++) {
        g.setColor(i <= (userRating + 1) ? 0xF4A535 : 0x888888);
        g.drawString("*", 10 + (i * 20), curY, Graphics.LEFT | Graphics.TOP);
    }
    curY += 25;
    g.setColor(0x0000AA);
    g.drawLine(5, curY, w - 5, curY);
    curY += 5;
    g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
    g.setColor(0x000000);
    g.drawString("Comments:", 5, curY, Graphics.LEFT | Graphics.TOP);
    curY += fontHeight + 5;
    if (loadingComments) {
        g.setColor(0x888888);
        g.drawString("Loading...", 10, curY, Graphics.LEFT | Graphics.TOP);
    } else {
        for (int i = 0; i < commentLines.size(); i++) {
            String line = (String) commentLines.elementAt(i);
            Object imgObj = (i < commentImages.size()) ? commentImages.elementAt(i) : null;
            
            if (line.startsWith("[B]")) {
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
                g.setColor(0x000000);
                g.drawString(line.substring(3), 10, curY, Graphics.LEFT | Graphics.TOP);
                curY += fontHeight;
            } else if (imgObj instanceof Image) {
        Image img = (Image) imgObj;
        int boxW = 64;
        int boxH = 64;
        g.setColor(0xEEEEEE);
        g.fillRect(15, curY, boxW, boxH);
        g.setColor(0xCCCCCC);
        g.drawRect(15, curY, boxW, boxH);
        int imgW = img.getWidth();
        int imgH = img.getHeight();
        int drawX = 15 + (boxW - imgW) / 2;
        int drawY = curY + (boxH - imgH) / 2;
        g.setClip(15, curY, boxW, boxH);
        g.drawImage(img, drawX, drawY, Graphics.LEFT | Graphics.TOP);
        g.setClip(0, 0, w, mainH);
        
        curY += boxH + 5;
    } else if ("LOADING".equals(imgObj)) {
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
                g.setColor(0x888888);
                g.drawString("Loading image...", 15, curY, Graphics.LEFT | Graphics.TOP);
                curY += fontHeight;
            } else {
                g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
                g.setColor(0x444444);
                g.drawString(line, 15, curY, Graphics.LEFT | Graphics.TOP);
                curY += fontHeight;
            }
        }
    }
    g.setClip(0, 0, w, h);
    drawButton(g, "Download", 0, 0, mainH, w / 2, footerHeight);
    drawButton(g, "Back", 1, w / 2, mainH, w / 2, footerHeight);
}

    private void drawButton(Graphics g, String label, int idx, int x, int y, int w, int h) {
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        if (selectedButton == idx) {
            g.setColor(0x0000AA);
            g.fillRect(x, y, w, h);
            g.setColor(0xFFFFFF);
        } else {
            g.setColor(0xDDDDDD);
            g.fillRect(x, y, w, h);
            g.setColor(0);
        }
        g.drawString(label, x + w / 2, y + (h - 14) / 2, Graphics.HCENTER | Graphics.TOP);
    }

    public void commandAction(Command c, Displayable d) {
        if (c == selectCmd) {
            handleAction();
        } else if (c == backCmd) {
            display.setCurrent(storeCanvas);
        } else if (c == rateCmd) {
            showVoteForm();
        } else if (c == commentCmd) {
        if (loggedInUser.length() == 0) {
            Alert a = new Alert("Login Required", "Please login from the main menu first.", null, AlertType.WARNING);
            a.setTimeout(2500);
            display.setCurrent(a, this);
        } else {
            showCommentForm();
        }
    }
    }
    
private void showCommentForm() {
    final TextBox commentBox = new TextBox("Write Comment", "", 256, javax.microedition.lcdui.TextField.ANY);
    final Command sendCmd = new Command("Send", Command.OK, 1);
    commentBox.addCommand(sendCmd);
    commentBox.addCommand(backCmd);

    commentBox.setCommandListener(new CommandListener() {
        public void commandAction(Command c, Displayable d) {
            if (c == sendCmd) {
                postComment(commentBox.getString());
                display.setCurrent(DetailCanvas.this);
            } else if (c == backCmd) {
                display.setCurrent(DetailCanvas.this);
            }
        }
    });
    display.setCurrent(commentBox);
}

private void postComment(final String commentText) {
    new Thread(new Runnable() {
        public void run() {
            HttpConnection hc = null; OutputStream os = null;
            try {
                String target = "http://kumia.my.id/store_comments.php?action=post&app_id=" + appId;
                String fullUrl = target;
                
                hc = (HttpConnection) Connector.open(fullUrl);
                hc.setRequestMethod(HttpConnection.POST);
                hc.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                hc.setRequestProperty("User-Agent", "Nokia6300/2.0 (05.50)");
                String postData = "username=" + urlEncode(loggedInUser) + 
                                  "&password=" + urlEncode(loggedInPass) + 
                                  "&comment=" + urlEncode(commentText);

                byte[] postBytes = postData.getBytes();
                hc.setRequestProperty("Content-Length", Integer.toString(postBytes.length));

                os = hc.openOutputStream();
                os.write(postBytes);
                os.flush();

                int responseCode = hc.getResponseCode();
                log("postComment: response code = " + responseCode);
                InputStream is = hc.openInputStream();
                StringBuffer sb = new StringBuffer();
                int ch;
                while ((ch = is.read()) != -1) {
                    sb.append((char)ch);
                }
                is.close();
                log("postComment response: " + sb.toString());
                fetchComments(); 
                
            } catch (Exception e) {
                log("postComment Exception: " + e.getMessage());
            } finally {
                cleanup(hc, null, null, os);
            }
        }
    }).start();
}

    protected void keyPressed(int keyCode) {
        int action = getGameAction(keyCode);
        if (keyCode == Canvas.KEY_NUM5 || action == Canvas.FIRE || keyCode == -5 || keyCode == 53 || keyCode == 103 || keyCode == -10 || keyCode == 10) handleAction();
        else if (action == Canvas.UP || keyCode == Canvas.KEY_NUM2 || keyCode == 50 || keyCode == 116 || keyCode == -1) scrollY = Math.max(0, scrollY - 20);
        else if (action == Canvas.DOWN || keyCode == Canvas.KEY_NUM8 || keyCode == 56 || keyCode == 98 || keyCode == -2) scrollY += 20;
        else if (action == Canvas.LEFT || keyCode == Canvas.KEY_NUM4 || keyCode == -3 || keyCode == 102 || keyCode == 52) { selectedButton = 0; repaint(); }
        else if (action == Canvas.RIGHT || keyCode == Canvas.KEY_NUM6 || keyCode == -4 || keyCode == 104 || keyCode == 54) { selectedButton = 1; repaint(); }
        repaint();
    }

    private void handleAction() {
        if (selectedButton == 0) {
            new Thread(new DownloadRunnable(url, name)).start();
        } else {
            display.setCurrent(storeCanvas);
        }
    }

    protected void pointerPressed(int x, int y) {
        if (isSending) return;
        int adjustedStarsY = starsContentY - scrollY;
        if (y >= starsY && y <= starsY + 30) {
            int starHit = (x - 10) / 20;
            if (starHit >= 0 && starHit < 5) {
                sendRating(starHit);
                return;
            }
        }

        if (y > getHeight() - footerHeight) {
            int b = x < getWidth() / 2 ? 0 : 1;
            if (selectedButton == b) {
                handleAction();
            } else {
                selectedButton = b;
                repaint();
            }
        } else {
            lastPointerY = y;
        }
    }

    protected void pointerDragged(int x, int y) {
        scrollY += (lastPointerY - y);
        lastPointerY = y;
        if (scrollY < 0) scrollY = 0;
        repaint();
    }
}

private void showDescription(int index) {
        if (index < 0 || index >= filteredNames.size()) return;

        String name = (String) filteredNames.elementAt(index);
        String url  = (String) filteredUrls.elementAt(index);
        String iconUrl = (String) filteredIconUrls.elementAt(index);
        String desc = (String) filteredDescs.elementAt(index);
        String realId = (String) filteredIds.elementAt(index);
        DetailCanvas detailCanvas = new DetailCanvas(name, desc, url, iconUrl, realId);
        display.setCurrent(detailCanvas);
    }

    private void saveSettings() {
        try {
            RecordStore rs = RecordStore.openRecordStore("AppSettings", true);
            StringBuffer sb = new StringBuffer(selectedPath);
            for (int i = 0; i < customRepoUrls.size(); i++) {
                sb.append("|").append((String) customRepoUrls.elementAt(i));
            }
            byte[] data = sb.toString().getBytes();
            if (rs.getNumRecords() > 0) rs.setRecord(1, data, 0, data.length);
            else rs.addRecord(data, 0, data.length);
            rs.closeRecordStore();
        } catch (Exception e) {}
    }

    private void loadSettings() {
        try {
            RecordStore rs = RecordStore.openRecordStore("AppSettings", true);
            if (rs.getNumRecords() > 0) {
                String raw = new String(rs.getRecord(1)).trim();
                customRepoUrls.removeAllElements();
                int pStart = 0, pEnd;
                Vector parts = new Vector();
                while ((pEnd = raw.indexOf('|', pStart)) != -1) {
                    parts.addElement(raw.substring(pStart, pEnd).trim());
                    pStart = pEnd + 1;
                }
                parts.addElement(raw.substring(pStart).trim());

                if (parts.size() > 0) {
                    selectedPath = (String) parts.elementAt(0);
                    for (int i = 1; i < parts.size(); i++) {
                        String u = (String) parts.elementAt(i);
                        if (u.length() > 0) customRepoUrls.addElement(u);
                    }
                }
            }
            rs.closeRecordStore();
        } catch (Exception e) {}
    }

    private void validateRoot() {
    if (selectedPath != null && selectedPath.length() > 0) return;
    selectedPath = "";
}

private void saveJarToPhone(String jarUrl, String fileName) {
    if (selectedPath == null || selectedPath.length() == 0 || selectedPath.equals("file:///")) {
        pendingJarUrl = jarUrl;
        pendingJarName = fileName;
        chooseSavePath(null);
        return;
    }

    HttpConnection hc = null; FileConnection fc = null;
    InputStream is = null; OutputStream os = null;

    String suffix = "_jar";
    String lowUrl = jarUrl.toLowerCase();
    
    if (lowUrl.indexOf(".zip") != -1) suffix = "_zip";
    else if (lowUrl.indexOf(".7z") != -1) suffix = "_7z";
    else if (lowUrl.indexOf(".mp3") != -1) suffix = ".mp3";
    else if (lowUrl.indexOf(".gif") != -1) suffix = ".gif";
    else if (lowUrl.indexOf(".htm") != -1) suffix = "_html";
    else if (lowUrl.indexOf(".jad") != -1) suffix = "_jad";
    else if (lowUrl.indexOf(".txt") != -1) suffix = "_txt";
    else if (lowUrl.indexOf(".nth") != -1) suffix = "_nth";

    String cleanName = fileName.replace(' ', '_').replace('.', '_');
    
    String localPath = selectedPath + (selectedPath.endsWith("/") ? "" : "/") 
        + cleanName + suffix;

    try {
        hc = (HttpConnection) Connector.open(jarUrl);
        hc.setRequestProperty("User-Agent", "Nokia6300/2.0 (05.50)");
        if (hc.getResponseCode() != 200) 
            throw new IOException("HTTP ERROR " + hc.getResponseCode());

        int contentLength = (int) hc.getLength();

        is = hc.openInputStream();
        fc = (FileConnection) Connector.open(localPath, Connector.READ_WRITE);
        if (fc.exists()) { 
            fc.delete(); 
            fc.close(); 
            fc = (FileConnection) Connector.open(localPath, Connector.READ_WRITE); 
        }
        fc.create();
        os = fc.openOutputStream();

        ProgressCanvas progress = new ProgressCanvas(fileName, contentLength);
        display.setCurrent(progress);

        byte[] buf = new byte[1024]; int read; int totalRead = 0;
        while ((read = is.read(buf)) != -1) {
            os.write(buf, 0, read);
            totalRead += read;
            progress.update(totalRead); 
        }

        Alert a = new Alert("Success", "Saved to:\n" + localPath, null, AlertType.CONFIRMATION);
        a.setTimeout(Alert.FOREVER);
        display.setCurrent(a, storeCanvas);
    } catch (Exception e) { 
        log("DL ERR: " + e.toString());
        Alert err = new Alert("Error", "Download failed:\n" + e.getMessage(), null, AlertType.ERROR);
        err.setTimeout(Alert.FOREVER);
        display.setCurrent(err, storeCanvas);
    }
    finally { cleanup(hc, is, fc, os); }
}

private class ProgressCanvas extends Canvas {
    private String fileName;
    private int totalBytes;
    private int downloadedBytes;

    ProgressCanvas(String fileName, int totalBytes) {
        this.fileName = fileName;
        this.totalBytes = totalBytes;
        this.downloadedBytes = 0;
    }

    public void update(int downloaded) {
        this.downloadedBytes = downloaded;
        repaint();
        serviceRepaints(); 

    }

    protected void paint(Graphics g) {
        int w = getWidth();
        int h = getHeight();

        g.setColor(0xFFFFFF);
        g.fillRect(0, 0, w, h);

        g.setColor(0x000088);
        g.fillRect(0, 0, w, 20);
        g.setColor(0xFFFFFF);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL));
        g.drawString("Downloading...", w / 2, 2, Graphics.HCENTER | Graphics.TOP);

        g.setColor(0x000000);
        g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL));
        String displayName = fileName.length() > 20 ? fileName.substring(0, 17) + "..." : fileName;
        g.drawString(displayName, w / 2, h / 2 - 40, Graphics.HCENTER | Graphics.TOP);

        int barX = 10, barY = h / 2 - 15, barW = w - 20, barH = 18;
        g.setColor(0xDDDDDD);
        g.fillRect(barX, barY, barW, barH);

        int fillW = 0;
        if (totalBytes > 0) {
            fillW = (downloadedBytes * barW) / totalBytes;
        } else {

            fillW = barW / 3;  

        }
        g.setColor(0x0000AA);
        g.fillRect(barX, barY, fillW, barH);

        g.setColor(0x888888);
        g.drawRect(barX, barY, barW, barH);

        g.setColor(0x000000);
        String label;
        if (totalBytes > 0) {
            int pct = (downloadedBytes * 100) / totalBytes;
            label = pct + "% (" + (downloadedBytes / 1024) + " / " + (totalBytes / 1024) + " KB)";
        } else {
            label = (downloadedBytes / 1024) + " KB downloaded";
        }
        g.drawString(label, w / 2, h / 2 + 8, Graphics.HCENTER | Graphics.TOP);
    }
}

    private void showSearchBox() {
        Command okCmd = new Command("OK", Command.OK, 1);
        TextBox sb = new TextBox("Search App", "", 20, 0);
        sb.addCommand(okCmd); sb.addCommand(backCmd);
        sb.setCommandListener(new SearchListener(sb, okCmd));
        display.setCurrent(sb);
    }

    private void showSettingsMenu() {
        settingsMenu = new List("Settings", List.IMPLICIT);
        settingsMenu.append("Set Download Path", null);
        settingsMenu.append("Manage Repositories", null);
        settingsMenu.addCommand(backCmd); settingsMenu.setCommandListener(this);
        display.setCurrent(settingsMenu);
    }

    private void showRepoListCanvas(boolean isStartup) {
        RepoListCanvas canvas = new RepoListCanvas(isStartup);
        display.setCurrent(canvas);
    }

    private void showRepoEditor(int index, boolean isStartup) {
        Command saveCmd = new Command("Save", Command.OK, 1);
        String initialText = (index >= 0 && index < customRepoUrls.size()) ? (String) customRepoUrls.elementAt(index) : "";
        TextBox rb = new TextBox(index >= 0 ? "Edit Repo URL" : "Add Repo URL", initialText, 256, 0);
        rb.addCommand(saveCmd); rb.addCommand(backCmd);
        rb.setCommandListener(new RepoInputListener(rb, saveCmd, index, isStartup));
        display.setCurrent(rb);
    }

    private void chooseSavePath(String path) {
        List pl = new List((path == null) ? "Select Root" : path, List.IMPLICIT);
        pl.addCommand(backCmd); pl.addCommand(selectHereCmd); pl.setCommandListener(this);
        FileConnection fc = null;
        try {
            Enumeration items;
            if (path == null) items = FileSystemRegistry.listRoots();
            else { fc = (FileConnection) Connector.open("file:///" + path, Connector.READ); items = fc.list(); }
            while (items.hasMoreElements()) {
                String item = (String) items.nextElement();
                if (path == null || item.endsWith("/")) pl.append(item, null);
            }
            display.setCurrent(pl);
        } catch (Exception e) {} finally { if (fc != null) try { fc.close(); } catch (Exception e) {} }
    }

public void commandAction(Command c, Displayable d) {
        if (d == storeCanvas) {
            if (c == downloadCmd) {
                showDescription(storeCanvas.getSelectedIndex());
            } else if (c == loginCmd) {
                showLoginForm();
            } else if (c == settingsCmd) {
                showSettingsMenu();
            } else if (c == searchCmd) {
                showSearchBox();
            } else if (c == refreshCmd) {
                new Thread(this).start();
            } else if (c == clearSearchCmd) {
                updateDisplay(null);
            }
        } 

        else if (d instanceof List && ((List)d).getTitle().equals("Categories")) {
            if (c == List.SELECT_COMMAND) {
                currentCategory = ((List)d).getString(((List)d).getSelectedIndex());
                updateDisplay(null); 

            } else if (c == backCmd) {
                display.setCurrent(storeCanvas);
            }
        }
        else if (d == settingsMenu) {
            if (c == backCmd) {
                display.setCurrent(storeCanvas);
            } else if (c == List.SELECT_COMMAND) {
                int idx = settingsMenu.getSelectedIndex();
                if (idx == 0) chooseSavePath(null); 
                else showRepoListCanvas(false);
            }
        } else if (d instanceof List && c == backCmd) {
    String title = ((List) d).getTitle();
    if (title.equals("Select Root")) {
        if (pendingJarUrl != null) {
            pendingJarUrl = null;
            pendingJarName = null;
            display.setCurrent(storeCanvas);
        } else {
            display.setCurrent(settingsMenu);
        }
    } else {
        String p = title.substring(0, title.length() - 1);
        int slash = p.lastIndexOf('/');
        chooseSavePath(slash == -1 ? null : p.substring(0, slash + 1));
    }
} else if (d instanceof List && c == selectHereCmd) {
    selectedPath = "file:///" + ((List)d).getTitle(); 
    saveSettings(); 
    if (pendingJarUrl != null) {
        String u = pendingJarUrl;
        String n = pendingJarName;
        pendingJarUrl = null;
        pendingJarName = null;
        new Thread(new DownloadRunnable(u, n)).start();
    } else {
        display.setCurrent(storeCanvas);
    }
} else if (d instanceof List && c == List.SELECT_COMMAND) {
            List l = (List)d; 
            String title = l.getTitle();
            String selected = l.getString(l.getSelectedIndex());
            String newPath = title.equals("Select Root") ? selected : title + selected;
            chooseSavePath(newPath);
        } else if (c == backCmd) {
            display.setCurrent(storeCanvas);
        }
    }

private void showLoginForm() {
    final Form loginForm = new Form("Kumiabook Login");
    final javax.microedition.lcdui.TextField userField = new javax.microedition.lcdui.TextField("Username:", loggedInUser, 32, javax.microedition.lcdui.TextField.ANY);
    final javax.microedition.lcdui.TextField passField = new javax.microedition.lcdui.TextField("Password:", loggedInPass, 32, javax.microedition.lcdui.TextField.PASSWORD);
    
    loginForm.append(userField);
    loginForm.append(passField);

    final Command saveLoginCmd = new Command("Login", Command.OK, 1);
    loginForm.addCommand(saveLoginCmd);
    loginForm.addCommand(backCmd);

    loginForm.setCommandListener(new CommandListener() {
        public void commandAction(Command c, Displayable d) {
            if (c == saveLoginCmd) {
                final String user = userField.getString();
                final String pass = passField.getString();
                Alert loadingAlert = new Alert("Logging In", "Verifying credentials...", null, AlertType.INFO);
                loadingAlert.setTimeout(Alert.FOREVER);
                display.setCurrent(loadingAlert);
                new Thread(new Runnable() {
                    public void run() {
                        verifyLogin(user, pass, loginForm);
                    }
                }).start();
                
            } else if (c == backCmd) {
                display.setCurrent(storeCanvas);
            }
        }
    });
    
    display.setCurrent(loginForm);
}

private void verifyLogin(String user, String pass, Form fallbackForm) {
    HttpConnection hc = null;
    OutputStream os = null;
    InputStream is = null;
    try {
        String target = "http://kumia.my.id/store_comments.php?action=login";
        String fullUrl = target;
        
        hc = (HttpConnection) Connector.open(fullUrl);
        hc.setRequestMethod(HttpConnection.POST);
        hc.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        hc.setRequestProperty("User-Agent", "Nokia6300/2.0 (05.50)");
        
        String postData = "username=" + urlEncode(user) + "&password=" + urlEncode(pass);
        byte[] postBytes = postData.getBytes();
        hc.setRequestProperty("Content-Length", Integer.toString(postBytes.length));

        os = hc.openOutputStream();
        os.write(postBytes);
        os.flush();

        if (hc.getResponseCode() == 200) {
            is = hc.openInputStream();
            StringBuffer sb = new StringBuffer();
            int ch;
            while ((ch = is.read()) != -1) sb.append((char)ch);

            String response = sb.toString().trim();
            log("verifyLogin response: " + response);
            
            if (response.startsWith("SUCCESS")) {
                loggedInUser = user;
                loggedInPass = pass;
                saveLoginData();
                Alert successAlert = new Alert("Success", "Logged in successfully!", null, AlertType.CONFIRMATION);
                successAlert.setTimeout(2000);
                display.setCurrent(successAlert, storeCanvas);
            } else {
                String errorMsg = response.indexOf('|') != -1 ? response.substring(response.indexOf('|') + 1) : "Invalid credentials.";
                Alert errorAlert = new Alert("Login Failed", errorMsg, null, AlertType.ERROR);
                errorAlert.setTimeout(Alert.FOREVER);
                display.setCurrent(errorAlert, fallbackForm);
            }
        } else {
            Alert errorAlert = new Alert("Error", "Server error: " + hc.getResponseCode(), null, AlertType.ERROR);
            errorAlert.setTimeout(Alert.FOREVER);
            display.setCurrent(errorAlert, fallbackForm);
        }
    } catch (Exception e) {
        log("verifyLogin Exception: " + e.getMessage());
        Alert errorAlert = new Alert("Error", "Connection failed. Please check your internet.", null, AlertType.ERROR);
        errorAlert.setTimeout(Alert.FOREVER);
        display.setCurrent(errorAlert, fallbackForm);
    } finally {
        cleanup(hc, is, null, os);
    }
}

private String urlEncode(String s) {
        StringBuffer sbuf = new StringBuffer();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')) {
                sbuf.append(ch);
            } else {
                sbuf.append('%');
                String hex = Integer.toHexString(ch).toUpperCase();
                if (hex.length() == 1) sbuf.append('0');
                sbuf.append(hex);
            }
        }
        return sbuf.toString();
    }

    private Image blankImage = null;

    private Image getBlank() {
        if (blankImage == null) {
            try { blankImage = Image.createImage("/blank.png"); } catch (Exception e) {}
        }
        return blankImage;
    }

    private Image fetchIcon(String url) {
        HttpConnection hc = null; InputStream is = null;
        try {
            hc = (HttpConnection) Connector.open(url); hc.setRequestProperty("User-Agent", "Nokia6300/2.0 (05.50)");
            is = hc.openInputStream(); ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[512]; int len;
            while ((len = is.read(buf)) != -1) baos.write(buf, 0, len);
            byte[] data = baos.toByteArray(); return Image.createImage(data, 0, data.length);
        } catch (Exception e) { return getBlank(); } finally { cleanup(hc, is, null, null); }
    }

    private void log(String msg) { System.out.println("[Midlet] " + msg); }
    private void cleanup(HttpConnection hc, InputStream is, FileConnection fc, OutputStream os) {
        try { if (is != null) is.close(); } catch (Exception e) {}
        try { if (os != null) os.close(); } catch (Exception e) {}
        try { if (hc != null) hc.close(); } catch (Exception e) {}
        try { if (fc != null) fc.close(); } catch (Exception e) {}
    }
}