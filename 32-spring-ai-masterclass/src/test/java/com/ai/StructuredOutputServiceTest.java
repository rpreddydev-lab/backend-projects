package com.ai;

import com.ai.structured.MovieReview;
import com.ai.structured.Recipe;
import com.ai.structured.SentimentResult;
import com.ai.structured.StructuredOutputService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import com.ai.mock.TestChatModel;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * StructuredOutputService tests.
 *
 * MockChatModel returns a raw JSON string that Spring AI's entity() parser deserializes.
 */
class StructuredOutputServiceTest {

    private StructuredOutputService buildService(String jsonResponse) {
        TestChatModel mock = new TestChatModel(jsonResponse);
        ChatClient client = ChatClient.builder(mock).build();
        return new StructuredOutputService(client);
    }

    @Test
    void reviewMovie_deserializesMovieReview() throws Exception {
        String json = new ObjectMapper().writeValueAsString(new MovieReview(
                "Inception", "Christopher Nolan", 2010, 9.0,
                "A mind-bending sci-fi thriller.",
                List.of("Original concept", "Great visuals"),
                List.of("Complex plot"),
                "must watch"
        ));

        StructuredOutputService service = buildService(json);
        MovieReview review = service.reviewMovie("Inception");

        assertThat(review.title()).isEqualTo("Inception");
        assertThat(review.director()).isEqualTo("Christopher Nolan");
        assertThat(review.rating()).isEqualTo(9.0);
        assertThat(review.recommendation()).isEqualTo("must watch");
    }

    @Test
    void generateRecipe_deserializesRecipe() throws Exception {
        String json = new ObjectMapper().writeValueAsString(new Recipe(
                "Pasta Carbonara", "Italian", 10, 20, 2,
                List.of("spaghetti", "eggs", "bacon", "parmesan"),
                List.of("Cook pasta", "Fry bacon", "Mix eggs and cheese", "Combine"),
                "easy"
        ));

        StructuredOutputService service = buildService(json);
        Recipe recipe = service.generateRecipe("Pasta Carbonara");

        assertThat(recipe.name()).isEqualTo("Pasta Carbonara");
        assertThat(recipe.cuisine()).isEqualTo("Italian");
        assertThat(recipe.ingredients()).contains("eggs");
        assertThat(recipe.difficulty()).isEqualTo("easy");
    }

    @Test
    void analyzeSentiment_deserializesSentimentResult() throws Exception {
        String json = new ObjectMapper().writeValueAsString(
                new SentimentResult("positive", 0.95, "The text expresses clear enthusiasm."));

        StructuredOutputService service = buildService(json);
        SentimentResult result = service.analyzeSentiment("I love this product!");

        assertThat(result.sentiment()).isEqualTo("positive");
        assertThat(result.confidence()).isGreaterThan(0.9);
    }
}
