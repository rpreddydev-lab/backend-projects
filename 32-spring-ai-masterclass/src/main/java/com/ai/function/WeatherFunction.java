package com.ai.function;

import java.util.function.Function;

/**
 * WeatherFunction — a demo "tool" that the LLM can call.
 *
 * Spring AI exposes Spring beans that implement Function<Request, Response>
 * as callable tools via @Bean (name becomes the function name).
 *
 * The model decides when to call this function based on the user's question.
 */
public class WeatherFunction implements Function<WeatherFunction.Request, WeatherFunction.Response> {

    public record Request(String city) {}

    public record Response(
            String city,
            double temperatureCelsius,
            String condition,
            int humidity
    ) {}

    @Override
    public Response apply(Request request) {
        // Simulate weather data (in production this calls a real weather API)
        return switch (request.city().toLowerCase()) {
            case "london"   -> new Response("London",    12.5, "Cloudy",  75);
            case "new york" -> new Response("New York",  18.0, "Sunny",   55);
            case "tokyo"    -> new Response("Tokyo",     22.3, "Partly Cloudy", 65);
            case "sydney"   -> new Response("Sydney",    25.1, "Clear",   40);
            default         -> new Response(request.city(), 20.0, "Unknown", 60);
        };
    }
}
