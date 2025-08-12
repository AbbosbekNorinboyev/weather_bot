package uz.brb.weather_bot.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Weather {
    private Integer id;
    private String name;
    private String country;
    private double lat;
    private double lon;
    private double temp_c;
    private double wind_kph;
    private int cloud;
}
