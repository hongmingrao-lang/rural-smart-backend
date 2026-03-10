package com.ruralsmart.mqtt;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.ruralsmart.dto.SensorDataDTO;
import com.ruralsmart.service.DeviceService;
import com.ruralsmart.service.SensorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@Slf4j
public class MqttMessageHandler {

    @Autowired
    private SensorService sensorService;

    @Autowired
    private DeviceService deviceService;

    /**
     * 处理设备数据
     */
    public void handleDeviceData(String topic, String payload) {
        try {
            JSONObject data = JSON.parseObject(payload);

            // 解析设备数据
            Integer deviceId = data.getInteger("deviceId");
            String deviceName = data.getString("deviceName");
            String sensorType = data.getString("sensorType");
            Double value = data.getDouble("value");
            String unit = data.getString("unit");
            String location = data.getString("location");

            // 创建传感器数据DTO
            SensorDataDTO sensorData = new SensorDataDTO();
            sensorData.setDeviceId(deviceId);
            sensorData.setDeviceName(deviceName);
            sensorData.setSensorType(sensorType);
            sensorData.setValue(value);
            sensorData.setUnit(unit);
            sensorData.setLocation(location);
            sensorData.setCreateTime(LocalDateTime.now());

            // 保存数据
            sensorService.receiveData(sensorData);

            log.debug("处理设备数据成功: deviceId={}, sensorType={}, value={}",
                    deviceId, sensorType, value);

        } catch (Exception e) {
            log.error("处理设备数据失败: {}", e.getMessage());
        }
    }

    /**
     * 处理设备状态
     */
    public void handleDeviceStatus(String topic, String payload) {
        try {
            JSONObject status = JSON.parseObject(payload);

            Integer deviceId = status.getInteger("deviceId");
            Boolean online = status.getBoolean("online");
            String lastValue = status.getString("lastValue");

            // 更新设备状态
            deviceService.updateDeviceStatus(deviceId, online, lastValue);

            log.debug("更新设备状态: deviceId={}, online={}", deviceId, online);

        } catch (Exception e) {
            log.error("处理设备状态失败: {}", e.getMessage());
        }
    }

    /**
     * 处理控制响应
     */
    public void handleControlResponse(String topic, String payload) {
        try {
            JSONObject response = JSON.parseObject(payload);

            Integer deviceId = response.getInteger("deviceId");
            String command = response.getString("command");
            Boolean success = response.getBoolean("success");
            String message = response.getString("message");

            log.info("设备控制响应: deviceId={}, command={}, success={}, message={}",
                    deviceId, command, success, message);

        } catch (Exception e) {
            log.error("处理控制响应失败: {}", e.getMessage());
        }
    }
}