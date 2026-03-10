package com.ruralsmart.mqtt;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;

@Service
@Slf4j
public class MqttService {

    @Autowired
    private MqttClient mqttClient;

    @Autowired
    private MqttMessageHandler messageHandler;

    @Value("${mqtt.qos:1}")
    private int qos;

    @Value("${mqtt.topics.device-data}")
    private String deviceDataTopic;

    @Value("${mqtt.topics.device-status}")
    private String deviceStatusTopic;

    @Value("${mqtt.topics.device-control}")
    private String deviceControlTopic;

    @PostConstruct
    public void init() {
        subscribeTopics();
    }


    private void subscribeTopics() {
        try {
            mqttClient.subscribe(deviceDataTopic, qos, (topic, message) -> {
                String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
                log.debug("收到MQTT消息: topic={}, payload={}", topic, payload);
                messageHandler.handleDeviceData(topic, payload);
            });

            mqttClient.subscribe(deviceStatusTopic, qos, (topic, message) -> {
                String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
                log.debug("收到设备状态: topic={}, payload={}", topic, payload);
                messageHandler.handleDeviceStatus(topic, payload);
            });

            mqttClient.subscribe(deviceControlTopic, qos, (topic, message) -> {
                String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
                log.debug("收到控制响应: topic={}, payload={}", topic, payload);
                messageHandler.handleControlResponse(topic, payload);
            });

            log.info("MQTT主题订阅完成");
        } catch (MqttException e) {
            log.error("MQTT订阅失败: {}", e.getMessage());
        }
    }


    public void publish(String topic, String message) {
        try {
            MqttMessage mqttMessage = new MqttMessage(message.getBytes(StandardCharsets.UTF_8));
            mqttMessage.setQos(qos);
            mqttMessage.setRetained(false);
            mqttClient.publish(topic, mqttMessage);
            log.debug("发布MQTT消息: topic={}, message={}", topic, message);
        } catch (MqttException e) {
            log.error("MQTT发布失败: topic={}, error={}", topic, e.getMessage());
            throw new RuntimeException("MQTT发布失败: " + e.getMessage());
        }
    }


    public void publishJson(String topic, Object message) {
        publish(topic, JSON.toJSONString(message));
    }


    public void disconnect() {
        try {
            mqttClient.disconnect();
            log.info("MQTT连接已断开");
        } catch (MqttException e) {
            log.error("MQTT断开连接失败: {}", e.getMessage());
        }
    }
}