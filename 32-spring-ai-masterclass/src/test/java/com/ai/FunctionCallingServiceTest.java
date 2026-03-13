package com.ai;

import com.ai.function.FunctionCallingService;
import com.ai.function.WeatherFunction;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import com.ai.mock.TestChatModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * FunctionCallingService tests.
 */
class FunctionCallingServiceTest {

    @Test
    void askWithWeatherTool_returnsResponse() {
        TestChatModel mock = new TestChatModel(
                "The current temperature in London is 12.5°C with cloudy conditions.");
        ChatClient client = ChatClient.builder(mock).build();
        FunctionCallingService service = new FunctionCallingService(client);

        String answer = service.askWithWeatherTool("What is the weather in London?");
        assertThat(answer).isNotBlank();
    }

    @Test
    void weatherFunction_returnsExpectedDataForLondon() {
        WeatherFunction fn = new WeatherFunction();
        WeatherFunction.Response r = fn.apply(new WeatherFunction.Request("london"));

        assertThat(r.city()).isEqualTo("London");
        assertThat(r.temperatureCelsius()).isEqualTo(12.5);
        assertThat(r.condition()).isEqualTo("Cloudy");
    }

    @Test
    void weatherFunction_returnsDefaultForUnknownCity() {
        WeatherFunction fn = new WeatherFunction();
        WeatherFunction.Response r = fn.apply(new WeatherFunction.Request("unknown city"));

        assertThat(r.city()).isEqualTo("unknown city");
        assertThat(r.temperatureCelsius()).isEqualTo(20.0);
    }

    @Test
    void weatherFunction_handlesMultipleCities() {
        WeatherFunction fn = new WeatherFunction();

        assertThat(fn.apply(new WeatherFunction.Request("new york")).condition()).isEqualTo("Sunny");
        assertThat(fn.apply(new WeatherFunction.Request("tokyo")).city()).isEqualTo("Tokyo");
        assertThat(fn.apply(new WeatherFunction.Request("sydney")).temperatureCelsius()).isEqualTo(25.1);
    }
}
