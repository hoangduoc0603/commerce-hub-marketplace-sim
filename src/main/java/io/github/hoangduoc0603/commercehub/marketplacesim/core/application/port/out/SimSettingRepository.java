package io.github.hoangduoc0603.commercehub.marketplacesim.core.application.port.out;

import org.springframework.data.jpa.repository.JpaRepository;

import io.github.hoangduoc0603.commercehub.marketplacesim.core.domain.SimSetting;

public interface SimSettingRepository extends JpaRepository<SimSetting, String>, InsertRepository<SimSetting> {
}
