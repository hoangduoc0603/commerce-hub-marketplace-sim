package io.github.hoangduoc0603.commercehub.marketplacesim.core.adapter.in.admin;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.SettingContributor;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.SettingDefinition;
import io.github.hoangduoc0603.commercehub.marketplacesim.core.application.SettingService;

// SIM-02, lớp hai: xem và ghi đè giả định AS-xx lúc đang chạy. DELETE quay về giá trị trong application.yaml.
@RestController
@AdminApi
@RequestMapping("/admin/settings")
class AdminSettingsController {

    private final Map<String, SettingDefinition> definitions;
    private final SettingService settings;

    AdminSettingsController(List<SettingContributor> contributors, SettingService settings) {
        this.definitions = contributors.stream()
                .flatMap(c -> c.settingDefinitions().stream())
                .collect(Collectors.toMap(SettingDefinition::key, Function.identity()));
        this.settings = settings;
    }

    enum Source {
        CONFIG, OVERRIDE
    }

    record SettingView(String key, String value, Source source, String description) {
    }

    @GetMapping
    List<SettingView> list() {
        return definitions.values().stream()
                .sorted(Comparator.comparing(SettingDefinition::key))
                .map(this::view)
                .toList();
    }

    record PutSettingRequest(@NotBlank @Size(max = 200) String value) {
    }

    @PutMapping("/{key}")
    SettingView put(@PathVariable String key, @Valid @RequestBody PutSettingRequest request) {
        SettingDefinition definition = definition(key);
        definition.validate(request.value());
        settings.put(key, request.value());
        return view(definition);
    }

    @DeleteMapping("/{key}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@PathVariable String key) {
        settings.reset(definition(key).key());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalidValue(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    private SettingDefinition definition(String key) {
        SettingDefinition definition = definitions.get(key);
        if (definition == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "unknown setting: " + key);
        }
        return definition;
    }

    private SettingView view(SettingDefinition definition) {
        return settings.override(definition.key())
                .map(value -> new SettingView(definition.key(), value, Source.OVERRIDE, definition.description()))
                .orElseGet(() -> new SettingView(definition.key(), definition.configuredValue(), Source.CONFIG,
                        definition.description()));
    }
}
