import org.springframework.cloud.contract.spec.Contract

/**
 * Spring Cloud Contract — Producer-side contract definition.
 *
 * This Groovy DSL file describes a concrete HTTP interaction that BOTH
 * the producer (this service) and any consumer must honour.
 *
 * The spring-cloud-contract-maven-plugin will:
 *  1. Read this file at build time
 *  2. Auto-generate an abstract JUnit test class pointing to OrderContractBase
 *  3. Run the generated test against the REAL running application (MockMvc)
 *  4. Package the stubs as a JAR (target/...-stubs.jar) for consumers
 *
 * Consumers use @AutoConfigureStubRunner to start a WireMock server loaded
 * from the stub JAR and make real HTTP calls against it — no producer needed.
 */
Contract.make {
    description "should return order details by id"

    request {
        method GET()
        url "/api/orders/1"
        headers {
            header("Authorization", "Basic dXNlcjpwYXNzd29yZA==")   // user:password base64
        }
    }

    response {
        status OK()
        headers {
            contentType applicationJson()
        }
        body(
            id: 1,
            status: "PENDING",
            totalAmount: $(anyNumber()),
            userId: $(anyPositiveInt()),
            items: []
        )
    }
}
