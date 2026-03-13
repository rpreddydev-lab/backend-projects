package com.mongodb.config;

import org.bson.types.Decimal128;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;

import java.math.BigDecimal;
import java.util.List;

/**
 * MongoConverterConfig — registers BigDecimal ↔ Decimal128 converters.
 *
 * By default Spring Data MongoDB serialises BigDecimal as a String.
 * That breaks MongoDB arithmetic operators ($multiply, $avg, $min, $max,
 * range queries such as $gte / $lte).
 *
 * Decimal128 is MongoDB's native 128-bit decimal type; converting to it
 * ensures that all numeric operations work correctly.
 *
 * This configuration is placed in a separate class so that test slices
 * (e.g. @DataMongoTest) can @Import it independently of the full
 * application context.
 *
 * IMPORTANT: Named static classes are used instead of lambdas because
 * Spring Data requires the generic type arguments to be resolvable at
 * runtime — type erasure causes lambda converters to fail with
 * "Couldn't resolve type arguments" at startup.
 */
@Configuration
public class MongoConverterConfig {

    @Bean
    public MongoCustomConversions mongoCustomConversions() {
        return new MongoCustomConversions(List.of(
                new BigDecimalToDecimal128Converter(),
                new Decimal128ToBigDecimalConverter()
        ));
    }

    /** Writes BigDecimal to MongoDB as Decimal128 (native numeric type). */
    static class BigDecimalToDecimal128Converter implements Converter<BigDecimal, Decimal128> {
        @Override
        public Decimal128 convert(BigDecimal source) {
            return new Decimal128(source);
        }
    }

    /** Reads Decimal128 from MongoDB back to BigDecimal. */
    static class Decimal128ToBigDecimalConverter implements Converter<Decimal128, BigDecimal> {
        @Override
        public BigDecimal convert(Decimal128 source) {
            return source.bigDecimalValue();
        }
    }
}
