package net.folleach.daintegrate;

import net.folleach.daintegrate.autocompete.IAutocomplete;
import net.folleach.daintegrate.configurations.TriggerDto;
import net.folleach.daintegrate.descriptors.HandlerDescriptor;
import net.folleach.daintegrate.descriptors.PropertiesDescriptor;
import net.folleach.daintegrate.descriptors.SensitiveDescriptor;
import net.folleach.daintegrate.listeners.IListener;
import net.folleach.daintegrate.sensitives.ISensitive;
import net.folleach.daintegrate.web.models.info.*;
import net.folleach.dontaionalerts.ReadOnlyDonationAlertsEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class DonationAlertsIntegrate {
    public static final DonationAlertsIntegrate Instance = new DonationAlertsIntegrate();
    public static final String WebConfigUrl = "http://localhost:5039";
    public static final String WebConfigWs = "ws://localhost:5039/ws";

    private ConcurrentHashMap<String, PropertiesDescriptor> entities = new ConcurrentHashMap<>();
    private ConcurrentHashMap<String, HandlerDescriptor> handlers = new ConcurrentHashMap<>();
    private ConcurrentHashMap<String, SensitiveDescriptor> sensitives = new ConcurrentHashMap<>();
    private ConcurrentHashMap<String, IAutocomplete> autocompletions = new ConcurrentHashMap<>();
    private TriggerDto[] triggers;
    private ArrayList<IListener<ReadOnlyDonationAlertsEvent>> listeners = new ArrayList<>();
    private IConfigurationSource fileConfigurationSource;
    private IConfigurationSource webConfigurationSource;

    public DonationAlertsIntegrate()
    {
    }

    public static IModuleConfiguration configure(String modId, String modUrl) {
        return new ModuleConfiguration(modId, modUrl);
    }

    static <T extends IHandler> void registerHandler(T handler, SubModule module, HashMap<String, String> autocomplete) {
        var descriptor = new PropertiesDescriptor<T>(handler, new EntityId(module, handler.getImplementationId(), "handler"), autocomplete);
        Instance.entities.put(descriptor.getUniqueId(), descriptor);
        Instance.handlers.put(descriptor.getUniqueId(), new HandlerDescriptor(handler, descriptor));
    }

    static <T extends ISensitive> void registerSensitive(T sensitive, SubModule module, HashMap<String, String> autocomplete) {
        var descriptor = new PropertiesDescriptor<T>(sensitive, new EntityId(module, sensitive.getImplementationId(), "sensitive"), autocomplete);
        Instance.entities.put(descriptor.getUniqueId(), descriptor);
        Instance.sensitives.put(descriptor.getUniqueId(), new SensitiveDescriptor(sensitive, descriptor));
    }

    static <T> void registerAutocomplete(String id, IAutocomplete<T> autocomplete) {
        Instance.autocompletions.put(id, autocomplete);
    }

    static void registerEventListener(IListener<ReadOnlyDonationAlertsEvent> listener) {
        Instance.listeners.add(listener);
    }

    static void setFileConfigurationSource(IConfigurationSource source) {
        Instance.fileConfigurationSource = source;
    }

    static void setWebConfigurationSource(IConfigurationSource source) {
        Instance.webConfigurationSource = source;
    }

    static void enableFileConfigurationSource() {
        Instance.fileConfigurationSource.startListening();
    }

    public static Iterator<HandlerDescriptor> getHandler() {
        return Instance.handlers.elements().asIterator();
    }

    public static Iterator<IListener<ReadOnlyDonationAlertsEvent>> getEventListeners() {
        return Instance.listeners.iterator();
    }

    public static boolean knownEntity(String id) {
        return Instance.entities.containsKey(id);
    }

    public static PropertiesDescriptor getProperties(String id) {
        return Instance.entities.get(id);
    }

    public static SensitiveDescriptor getSensitive(String id) {
        return Instance.sensitives.get(id);
    }

    public static HandlerDescriptor getHandler(String id) {
        return Instance.handlers.get(id);
    }

    public static Stream<TriggerDto> getTriggers() {
        return Arrays.stream(Instance.triggers);
    }

    public static ModInfo generateModInfo() {
        var info = new ModInfo();
        var byModule = new HashMap<SubModule, Pair<ArrayList<HandlerInfo>, ArrayList<SensitiveInfo>>>();
        // todo: reduce duplicate
        Instance.handlers.forEach((k, v) -> {
            var propertiesInfo = Arrays
                    .stream(v.getProperties().getPropertiesInfo());
            var module = v.getProperties().getModule();
            if (!byModule.containsKey(module))
                byModule.put(module, new Pair<>(new ArrayList<>(), new ArrayList<>()));
            var handlerInfo = new HandlerInfo();
            handlerInfo.id = v.getProperties().getUniqueId();
            handlerInfo.properties = propertiesInfo.toArray(PropertyInfo[]::new);
            byModule.get(module).getFirst().add(handlerInfo);
        });
        Instance.sensitives.forEach((k, v) -> {
            var sensitivesInfo = Arrays
                    .stream(v.getProperties().getPropertiesInfo());
            var module = v.getProperties().getModule();
            if (!byModule.containsKey(module))
                byModule.put(module, new Pair<>(new ArrayList<>(), new ArrayList<>()));
            var sensitiveInfo = new SensitiveInfo();
            sensitiveInfo.id = v.getProperties().getUniqueId();
            sensitiveInfo.properties = sensitivesInfo.toArray(PropertyInfo[]::new);
            byModule.get(module).getSecond().add(sensitiveInfo);
        });
        info.submodules = byModule.entrySet().stream().map(e -> {
            var module = e.getKey();
            var pair = e.getValue();
            var moduleInfo = new SubModuleInfo();
            moduleInfo.id = module.id();
            moduleInfo.url = module.url();
            moduleInfo.handlers = pair.getFirst().toArray(HandlerInfo[]::new);
            moduleInfo.sensitives = pair.getSecond().toArray(SensitiveInfo[]::new);
            return moduleInfo;
        }).toArray(SubModuleInfo[]::new);
        return info;
    }

    public static IAutocomplete getAutocomplete(String id) {
        if (Instance.autocompletions.containsKey(id))
            return Instance.autocompletions.get(id);
        return null;
    }

    void updateTriggers(TriggerDto[] triggers) {
        this.triggers = triggers;
    }
}
