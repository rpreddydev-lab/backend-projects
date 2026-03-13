package com.ai.function;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/functions")
public class FunctionCallingController {

    private final FunctionCallingService functionCallingService;

    public FunctionCallingController(FunctionCallingService functionCallingService) {
        this.functionCallingService = functionCallingService;
    }

    /** POST /api/functions/weather  body: { "question": "What is the weather in London?" } */
    @PostMapping("/weather")
    public Map<String, String> askWeather(@RequestBody Map<String, String> body) {
        String answer = functionCallingService.askWithWeatherTool(body.get("question"));
        return Map.of("answer", answer);
    }
}
