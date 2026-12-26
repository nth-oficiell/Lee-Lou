package com.churos.core;

import com.churos.ChurosSMP;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** Cycle de vie ordonne des modules. */
public final class ModuleManager {

    private final ChurosSMP plugin;
    private final Map<String, Module> modules = new LinkedHashMap<>();

    public ModuleManager(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    public void register(Module module) {
        if (modules.containsKey(module.id())) {
            throw new IllegalStateException("Module deja enregistre : " + module.id());
        }
        modules.put(module.id(), module);
    }

    public void enableAll() {
        for (Module module : modules.values()) {
            try {
                module.enable();
                plugin.getLogger().info("Module '" + module.id() + "' active (" + module.status() + ").");
            } catch (Throwable t) {
                plugin.getLogger().log(Level.SEVERE, "Echec de l'activation du module '" + module.id() + "'", t);
            }
        }
    }

    public void disableAll() {
        List<Module> reverse = new ArrayList<>(modules.values());
        java.util.Collections.reverse(reverse);
        for (Module module : reverse) {
            try {
                module.disable();
            } catch (Throwable t) {
                plugin.getLogger().log(Level.WARNING, "Echec de la desactivation du module '" + module.id() + "'", t);
            }
        }
    }

    public void reloadAll() {
        for (Module module : modules.values()) {
            try {
                module.reload();
            } catch (Throwable t) {
                plugin.getLogger().log(Level.WARNING, "Echec du rechargement du module '" + module.id() + "'", t);
            }
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(String id, Class<T> type) {
        Module module = modules.get(id);
        return type.isInstance(module) ? (T) module : null;
    }

    public Module get(String id) {
        return modules.get(id);
    }

    public boolean isEnabled(String id) {
        return modules.containsKey(id);
    }

    public Collection<Module> all() {
        return modules.values();
    }

    public List<String> ids() {
        return new ArrayList<>(modules.keySet());
    }
}
