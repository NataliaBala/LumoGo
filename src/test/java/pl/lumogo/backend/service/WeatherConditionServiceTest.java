package pl.lumogo.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.containsString;

class WeatherConditionServiceTest {

    @Test
    void readsCurrentValuesNotMidnight() {
        RestTemplate rest = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(rest).build();
        server.expect(requestTo(containsString("api.open-meteo.com/v1/forecast")))
            .andRespond(withSuccess("""
                {"current":{"time":"2026-11-09T14:15","temperature_2m":12.34,
                 "relative_humidity_2m":55,"wind_speed_10m":7.2}}
                """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("air-quality-api.open-meteo.com")))
            .andRespond(withSuccess("""
                {"current":{"time":"2026-11-09T14:00","us_aqi":31}}
                """, MediaType.APPLICATION_JSON));

        var result = new WeatherConditionService(rest).getTodayConditions(50.06, 19.94, TemperatureUnit.F);

        assertThat(result.date).isEqualTo("2026-11-09");
        assertThat(result.temperatureC).isEqualTo(12.3);
        assertThat(result.temperature).isEqualTo(54.1);
        assertThat(result.temperatureUnit).isEqualTo("F");
        assertThat(result.humidity).isEqualTo(55.0);
        assertThat(result.windSpeedKmh).isEqualTo(7.2);
        assertThat(result.aqi).isEqualTo(31);
        assertThat(result.score).isBetween(0, 100);
        server.verify();
    }

    @Test
    void readsSevenDayWeatherForecast() {
        RestTemplate rest = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(rest).build();
        server.expect(requestTo(containsString("daily=weather_code")))
            .andExpect(requestTo(containsString("forecast_days=7")))
            .andRespond(withSuccess("""
                {"daily":{
                  "time":["2026-11-09","2026-11-10","2026-11-11","2026-11-12","2026-11-13","2026-11-14","2026-11-15"],
                  "weather_code":[3,61,3,3,3,3,3],
                  "temperature_2m_max":[12.34,8.0,8.0,8.0,8.0,8.0,8.0],
                  "temperature_2m_min":[5.0,2.0,2.0,2.0,2.0,2.0,2.0],
                  "precipitation_probability_max":[20,75,20,20,20,20,20],
                  "sunrise":["2026-11-09T07:00","2026-11-10T07:02","2026-11-11T07:03","2026-11-12T07:04","2026-11-13T07:05","2026-11-14T07:06","2026-11-15T07:07"],
                  "sunset":["2026-11-09T16:00","2026-11-10T15:58","2026-11-11T15:57","2026-11-12T15:56","2026-11-13T15:55","2026-11-14T15:54","2026-11-15T15:53"],
                  "wind_speed_10m_max":[13.26,9.0,9.0,9.0,9.0,9.0,9.0]
                }}
                """, MediaType.APPLICATION_JSON));

        var result = new WeatherConditionService(rest).getWeatherForecast(50.06, 19.94, TemperatureUnit.F);

        assertThat(result.latitude).isEqualTo(50.06);
        assertThat(result.longitude).isEqualTo(19.94);
        assertThat(result.forecast).hasSize(7);
        assertThat(result.forecast.get(0).date).isEqualTo("2026-11-09");
        assertThat(result.forecast.get(0).weatherCode).isEqualTo(3);
        assertThat(result.forecast.get(0).maxTemperatureC).isEqualTo(12.3);
        assertThat(result.forecast.get(0).minTemperatureC).isEqualTo(5.0);
        assertThat(result.temperatureUnit).isEqualTo("F");
        assertThat(result.forecast.get(0).maxTemperature).isEqualTo(54.1);
        assertThat(result.forecast.get(0).minTemperature).isEqualTo(41.0);
        assertThat(result.forecast.get(0).precipitationProbabilityMax).isEqualTo(20);
        assertThat(result.forecast.get(0).sunrise).isEqualTo("2026-11-09T07:00");
        assertThat(result.forecast.get(0).sunset).isEqualTo("2026-11-09T16:00");
        assertThat(result.forecast.get(0).windSpeedMaxKmh).isEqualTo(13.3);
        server.verify();
    }
}