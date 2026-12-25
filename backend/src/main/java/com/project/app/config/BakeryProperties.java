package com.project.app.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalTime;

@Getter
@Setter
@ConfigurationProperties(prefix = "bakery")
public class BakeryProperties {

    private String timeZone = "";
    private LocalTime eatInCloseTime = LocalTime.of(20, 30);
    private LocalTime alcoholStartTime = LocalTime.of(17, 0);
    private int lowStockThreshold = 5;
    private int stockInMax = 30;
    private Store store = new Store();

    @Getter
    @Setter
    public static class Store {
        private String name;
        private String address;
        private String tel;
        private String registrationNo;
    }
}
