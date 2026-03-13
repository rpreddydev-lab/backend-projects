package com.ai.function;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

/**
 * FunctionConfig — registers function beans that Spring AI will expose
 * as tools to the language model.
 *
 * The bean name becomes the function name; @Description provides the
 * description the model uses to decide when to call the function.
 */
@Configuration
public class FunctionConfig {

    @Bean
    @Description("Get current weather information for a given city")
    public WeatherFunction currentWeather() {
        return new WeatherFunction();
    }
}
