package org.swarmforge.client.util;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.ObjectBinding;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.Tooltip;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.*;
import java.util.logging.Logger;

/**
 * Manages Internationalization (I18n) for the SwarmForge Client.
 * Supports dynamic locale switching and UTF-8 property resource bundles.
 */
public final class I18nManager {
    private static final Logger LOG = Logger.getLogger(I18nManager.class.getName());
    private static final I18nManager INSTANCE = new I18nManager();

    private final ObjectProperty<Locale> locale;
    private final List<Locale> supportedLocales;
    private ResourceBundle bundle;
    private ResourceBundle fallbackBundle;

    private I18nManager() {
        supportedLocales = Arrays.asList(
            Locale.ENGLISH,
            Locale.FRENCH,
            Locale.forLanguageTag("es"),
            Locale.forLanguageTag("de"),
            Locale.forLanguageTag("zh")
        );
        try {
            this.fallbackBundle = ResourceBundle.getBundle("i18n.messages", Locale.ENGLISH, new UTF8Control());
        } catch (Exception e) {
            LOG.warning("Could not load fallback bundle: " + e.getMessage());
        }

        Locale initialLocale = determineInitialLocale();

        locale = new SimpleObjectProperty<>(initialLocale);
        locale.addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                loadBundle(newValue);
                saveUserLocalePreference(newValue);
            }
        });
        loadBundle(initialLocale);
    }

    private Locale determineInitialLocale() {
        // 1. Try file-based preference in user home directory (~/.swarmforge/config.properties)
        try {
            java.io.File cfgFile = new java.io.File(System.getProperty("user.home"), ".swarmforge/config.properties");
            if (cfgFile.exists()) {
                java.util.Properties props = new java.util.Properties();
                try (java.io.FileInputStream in = new java.io.FileInputStream(cfgFile)) {
                    props.load(in);
                    String fileLang = props.getProperty("user_language");
                    if (fileLang != null && !fileLang.trim().isEmpty()) {
                        for (Locale loc : supportedLocales) {
                            if (loc.getLanguage().equalsIgnoreCase(fileLang.trim())) {
                                LOG.info("Loaded user language from config file: " + loc.getLanguage());
                                return loc;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("I18nManager").debug("Suppressed diagnostic: {}", ignored.getMessage()); }

        // 2. Try Java user Preferences node
        try {
            java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userNodeForPackage(I18nManager.class);
            String savedLang = prefs.get("user_language", null);
            if (savedLang != null && !savedLang.trim().isEmpty()) {
                for (Locale loc : supportedLocales) {
                    if (loc.getLanguage().equalsIgnoreCase(savedLang.trim())) {
                        LOG.info("Loaded user language preference: " + loc.getLanguage());
                        return loc;
                    }
                }
            }
        } catch (Exception e) {
            LOG.warning("Could not read user language preference: " + e.getMessage());
        }

        // 3. Fallback to OS system locale
        Locale sysLocale = Locale.getDefault();
        if (sysLocale != null) {
            String sysLang = sysLocale.getLanguage();
            for (Locale loc : supportedLocales) {
                if (loc.getLanguage().equalsIgnoreCase(sysLang)) {
                    LOG.info("Detected system language fallback: " + loc.getLanguage());
                    return loc;
                }
            }
        }

        LOG.info("Defaulting initial locale to English");
        return Locale.ENGLISH;
    }

    private void saveUserLocalePreference(Locale targetLocale) {
        if (targetLocale == null) return;
        // 1. Save to Java Preferences node
        try {
            java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userNodeForPackage(I18nManager.class);
            prefs.put("user_language", targetLocale.getLanguage());
            prefs.flush();
            LOG.info("Saved user language preference: " + targetLocale.getLanguage());
        } catch (Exception e) {
            LOG.warning("Could not save user language preference: " + e.getMessage());
        }

        // 2. Save to file ~/.swarmforge/config.properties for portability
        try {
            java.io.File dir = new java.io.File(System.getProperty("user.home"), ".swarmforge");
            if (!dir.exists()) dir.mkdirs();
            java.io.File cfgFile = new java.io.File(dir, "config.properties");
            java.util.Properties props = new java.util.Properties();
            if (cfgFile.exists()) {
                try (java.io.FileInputStream in = new java.io.FileInputStream(cfgFile)) {
                    props.load(in);
                } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("I18nManager").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
            }
            props.setProperty("user_language", targetLocale.getLanguage());
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(cfgFile)) {
                props.store(out, "SwarmForge Configuration");
            }
        } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("I18nManager").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
    }


    public static I18nManager getInstance() {
        return INSTANCE;
    }

    private void loadBundle(Locale targetLocale) {
        if (targetLocale == null) {
            targetLocale = Locale.ENGLISH;
        }
        try {
            ResourceBundle.clearCache();
            this.bundle = ResourceBundle.getBundle("i18n.messages", targetLocale, new UTF8Control());
        } catch (MissingResourceException e) {
            LOG.warning("Could not find resource bundle for locale " + targetLocale + ", falling back to English.");
            this.bundle = this.fallbackBundle;
        }
    }

    public Locale getLocale() {
        return locale.get();
    }

    public void setLocale(Locale newLocale) {
        if (newLocale == null) return;
        loadBundle(newLocale);
        if (!Objects.equals(this.locale.get(), newLocale)) {
            this.locale.set(newLocale);
        }
    }

    public ObjectProperty<Locale> localeProperty() {
        return locale;
    }

    public String get(String key, Object... args) {
        String pattern = null;
        if (bundle != null && bundle.containsKey(key)) {
            try {
                pattern = bundle.getString(key);
            } catch (MissingResourceException ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("I18nManager").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
        }
        if (pattern == null && fallbackBundle != null && fallbackBundle.containsKey(key)) {
            try {
                pattern = fallbackBundle.getString(key);
            } catch (MissingResourceException ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("I18nManager").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
        }
        if (pattern == null) {
            if (args != null && args.length == 1 && args[0] instanceof String fallback) {
                return fallback;
            }
            return key != null ? key : "";
        }
        if (args == null || args.length == 0) {
            return pattern;
        }
        boolean hasPrintf = pattern.indexOf('%') >= 0
                && (pattern.contains("%s") || pattern.contains("%d") || pattern.contains("%.") || pattern.contains("%f"));
        if (hasPrintf) {
            try {
                return String.format(locale.get(), pattern, args);
            } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("I18nManager").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
        }
        if (pattern.indexOf('{') < 0) {
            return pattern;
        }
        try {
            String msgPattern = pattern;
            if (msgPattern.contains("'") && !msgPattern.contains("''")) {
                msgPattern = msgPattern.replace("'", "''");
            }
            return MessageFormat.format(msgPattern, args);
        } catch (Exception e) {
            String result = pattern;
            for (int i = 0; i < args.length; i++) {
                result = result.replace("{" + i + "}", String.valueOf(args[i]));
            }
            return result;
        }
    }

    public boolean containsKey(String key) {
        if (key == null) return false;
        return (bundle != null && bundle.containsKey(key)) || (fallbackBundle != null && fallbackBundle.containsKey(key));
    }

    /**
     * Creates a StringBinding that automatically updates when the locale changes.
     * Useful for binding UI text properties.
     */
    public StringBinding createStringBinding(String key, Object... args) {
        return Bindings.createStringBinding(() -> get(key, args), locale);
    }

    /**
     * Creates an ObjectBinding&lt;Tooltip&gt; that automatically updates its text
     * when the locale changes. Useful for binding tooltipProperty() on controls.
     */
    public ObjectBinding<Tooltip> createTooltipBinding(String key, Object... args) {
        return Bindings.createObjectBinding(() -> {
            Tooltip tt = new Tooltip(get(key, args));
            tt.setWrapText(true);
            tt.setMaxWidth(420);
            return tt;
        }, locale);
    }

    public List<Locale> getSupportedLocales() {
        return supportedLocales;
    }

    // Inner class to handle UTF-8 properties files
    private static class UTF8Control extends ResourceBundle.Control {
        @Override
        public Locale getFallbackLocale(String baseName, Locale locale) {
            return Locale.ENGLISH;
        }

        @Override
        public List<Locale> getCandidateLocales(String baseName, Locale locale) {
            if (baseName == null) throw new NullPointerException();
            if (locale.equals(Locale.ROOT)) {
                return Collections.singletonList(Locale.ROOT);
            }
            List<Locale> candidates = new ArrayList<>();
            candidates.add(locale);
            if (!locale.getLanguage().isEmpty() && !locale.getCountry().isEmpty()) {
                candidates.add(Locale.forLanguageTag(locale.getLanguage()));
            }
            if (!locale.equals(Locale.ENGLISH)) {
                candidates.add(Locale.ENGLISH);
            }
            candidates.add(Locale.ROOT);
            return candidates;
        }

        @Override
        public ResourceBundle newBundle(String baseName, Locale locale, String format, ClassLoader loader, boolean reload)
                throws IllegalAccessException, InstantiationException, IOException {
            String bundleName = toBundleName(baseName, locale);
            String resourceName = toResourceName(bundleName, "properties");
            ResourceBundle bundle = null;
            InputStream stream = null;
            if (reload) {
                URL url = loader.getResource(resourceName);
                if (url != null) {
                    URLConnection connection = url.openConnection();
                    if (connection != null) {
                        connection.setUseCaches(false);
                        stream = connection.getInputStream();
                    }
                }
            } else {
                stream = loader.getResourceAsStream(resourceName);
            }
            if (stream != null) {
                try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    bundle = new PropertyResourceBundle(reader);
                }
            }
            return bundle;
        }
    }
}
