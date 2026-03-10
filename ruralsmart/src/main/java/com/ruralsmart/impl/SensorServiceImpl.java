package com.ruralsmart.impl;

import com.ruralsmart.dto.SensorDataDTO;
import com.ruralsmart.entity.Device;
import com.ruralsmart.entity.SensorData;
import com.ruralsmart.repository.DeviceRepository;
import com.ruralsmart.repository.SensorDataRepository;
import com.ruralsmart.service.AutomationService;
import com.ruralsmart.service.SensorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class SensorServiceImpl implements SensorService {

    @Autowired
    private SensorDataRepository sensorDataRepository;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private AutomationService automationService;

    @Value("${rural.automation.temperature-threshold:28}")
    private Double temperatureThreshold;

    @Value("${rural.automation.soil-moisture-threshold:30}")
    private Double soilMoistureThreshold;

    @Override
    @Transactional
    public SensorData receiveData(SensorDataDTO sensorDataDTO) {
        // 保存传感器数据
        SensorData sensorData = new SensorData();
        BeanUtils.copyProperties(sensorDataDTO, sensorData);
        sensorData.setCreateTime(LocalDateTime.now());
        SensorData savedData = sensorDataRepository.save(sensorData);

        // 更新设备状态
        Optional<Device> deviceOpt = deviceRepository.findById(sensorDataDTO.getDeviceId());
        if (deviceOpt.isPresent()) {
            Device device = deviceOpt.get();
            device.setOnline(true);
            device.setLastValue(String.valueOf(sensorDataDTO.getValue()));
            device.setLastSeen(LocalDateTime.now());
            deviceRepository.save(device);
        }

        // 触发自动化检查
        checkAutomationRules(sensorDataDTO);

        return savedData;
    }

    @Override
    public List<SensorData> getLatestData() {
        // 获取各类传感器的最新数据
        List<SensorData> latestData = new ArrayList<>();

        String[] sensorTypes = {"temperature", "humidity", "soil_moisture"};
        for (String sensorType : sensorTypes) {
            SensorData data = sensorDataRepository.findLatestBySensorType(sensorType);
            if (data != null) {
                latestData.add(data);
            }
        }

        return latestData;
    }

    @Override
    public List<SensorData> getDeviceData(Integer deviceId, Integer hours) {
        LocalDateTime startTime = LocalDateTime.now().minusHours(hours != null ? hours : 24);
        return sensorDataRepository.findByDeviceIdAndTimeRange(deviceId, startTime);
    }

    @Override
    public List<SensorData> getSensorData(String sensorType, Integer hours) {
        LocalDateTime startTime = LocalDateTime.now().minusHours(hours != null ? hours : 24);
        return sensorDataRepository.findBySensorTypeAndTimeRange(sensorType, startTime);
    }

    @Override
    public SensorData getLatestBySensorType(String sensorType) {
        return sensorDataRepository.findLatestBySensorType(sensorType);
    }

    @Override
    public Map<String, Object> getSensorStatistics(Integer hours) {
        hours = hours != null ? hours : 24;
        LocalDateTime startTime = LocalDateTime.now().minusHours(hours);

        Map<String, Object> stats = new HashMap<>();

        // 获取各类传感器的统计数据
        String[] sensorTypes = {"temperature", "humidity", "soil_moisture"};
        for (String sensorType : sensorTypes) {
            List<SensorData> dataList = sensorDataRepository.findBySensorTypeAndTimeRange(sensorType, startTime);
            if (!dataList.isEmpty()) {
                Map<String, Object> typeStats = new HashMap<>();

                // 最新值
                Double latestValue = dataList.get(0).getValue();
                typeStats.put("latest", latestValue);

                // 平均值
                Double average = dataList.stream()
                        .mapToDouble(SensorData::getValue)
                        .average()
                        .orElse(0.0);
                typeStats.put("average", average);

                // 最大值
                Double max = dataList.stream()
                        .mapToDouble(SensorData::getValue)
                        .max()
                        .orElse(0.0);
                typeStats.put("max", max);

                // 最小值
                Double min = dataList.stream()
                        .mapToDouble(SensorData::getValue)
                        .min()
                        .orElse(0.0);
                typeStats.put("min", min);

                // 数据点数量
                typeStats.put("count", dataList.size());

                stats.put(sensorType, typeStats);
            }
        }

        return stats;
    }

    /**
     * 检查并执行自动化规则
     */
    private void checkAutomationRules(SensorDataDTO sensorData) {
        // 简单的自动化规则
        if ("temperature".equals(sensorData.getSensorType())) {
            // 温度超过阈值，自动打开空调
            if (sensorData.getValue() > temperatureThreshold) {
                log.info("温度超过阈值 {}°C，触发自动化规则", temperatureThreshold);
                automationService.triggerTemperatureControl(sensorData.getValue());
            }
        } else if ("soil_moisture".equals(sensorData.getSensorType())) {
            // 土壤湿度低于阈值，自动灌溉
            if (sensorData.getValue() < soilMoistureThreshold) {
                log.info("土壤湿度低于阈值 {}%，触发自动化灌溉", soilMoistureThreshold);
                automationService.triggerIrrigation(sensorData.getValue());
            }
        }

        // 检查数据库中的自动化规则
        automationService.checkAllRules(sensorData);
    }
}