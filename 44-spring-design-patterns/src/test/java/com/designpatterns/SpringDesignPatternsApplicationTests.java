package com.designpatterns;

import com.designpatterns.builder.OrderRequest;
import com.designpatterns.chain.*;
import com.designpatterns.command.*;
import com.designpatterns.decorator.*;
import com.designpatterns.factory.NotificationFactory;
import com.designpatterns.observer.OrderEventPublisher;
import com.designpatterns.strategy.PaymentContext;
import com.designpatterns.template.CsvReportGenerator;
import com.designpatterns.template.PdfReportGenerator;
import com.designpatterns.proxy.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class SpringDesignPatternsApplicationTests {

    @Autowired PaymentContext paymentContext;
    @Autowired NotificationFactory notificationFactory;
    @Autowired OrderEventPublisher orderEventPublisher;
    @Autowired PdfReportGenerator pdfReport;
    @Autowired CsvReportGenerator csvReport;
    @Autowired UserService userService;

    @Test void contextLoads() { assertThat(paymentContext).isNotNull(); }

    /* ---- Strategy ---- */
    @Test void strategy_creditCard() {
        String result = paymentContext.pay("CREDIT_CARD", new BigDecimal("99.99"), "USD");
        assertThat(result).contains("CREDIT_CARD");
    }
    @Test void strategy_paypal() {
        assertThat(paymentContext.pay("PAYPAL", BigDecimal.TEN, "EUR")).contains("PAYPAL");
    }
    @Test void strategy_crypto() {
        assertThat(paymentContext.pay("CRYPTO", BigDecimal.ONE, "BTC")).contains("CRYPTO");
    }
    @Test void strategy_unknownThrows() {
        assertThatThrownBy(() -> paymentContext.pay("UNKNOWN", BigDecimal.ONE, "USD"))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test void strategy_allTypesRegistered() {
        assertThat(paymentContext.availablePaymentTypes()).containsExactlyInAnyOrder("CREDIT_CARD","PAYPAL","CRYPTO");
    }

    /* ---- Factory ---- */
    @Test void factory_email()  { assertThat(notificationFactory.create("EMAIL").send("a@b.com","Hi")).contains("EMAIL"); }
    @Test void factory_sms()    { assertThat(notificationFactory.create("SMS").send("+1234","Hi")).contains("SMS"); }
    @Test void factory_push()   { assertThat(notificationFactory.create("PUSH").send("device-1","Hi")).contains("PUSH"); }
    @Test void factory_unknown(){ assertThatThrownBy(() -> notificationFactory.create("FAX")).isInstanceOf(IllegalArgumentException.class); }

    /* ---- Builder ---- */
    @Test void builder_basicOrder() {
        OrderRequest order = OrderRequest.builder()
                .customerId("C1").addItem("Book").totalAmount(new BigDecimal("29.99")).build();
        assertThat(order.getCustomerId()).isEqualTo("C1");
        assertThat(order.getItems()).containsExactly("Book");
    }
    @Test void builder_missingCustomerThrows() {
        assertThatThrownBy(() -> OrderRequest.builder().addItem("X").build()).isInstanceOf(IllegalStateException.class);
    }
    @Test void builder_expressFlag() {
        OrderRequest order = OrderRequest.builder().customerId("C2").addItem("Phone").express().build();
        assertThat(order.isExpress()).isTrue();
    }

    /* ---- Observer ---- */
    @Test void observer_listenersRegistered() {
        assertThat(orderEventPublisher.getListeners()).containsExactlyInAnyOrder("EmailAlert","InventoryUpdate");
    }
    @Test void observer_placeOrderNotifiesAll() {
        assertThatCode(() -> orderEventPublisher.placeOrder("ORD-1","C1",99.0)).doesNotThrowAnyException();
    }

    /* ---- Decorator ---- */
    @Test void decorator_simple() {
        Coffee c = new SimpleCoffee();
        assertThat(c.getCost()).isEqualByComparingTo("1.00");
    }
    @Test void decorator_milk() {
        Coffee c = new MilkDecorator(new SimpleCoffee());
        assertThat(c.getCost()).isEqualByComparingTo("1.25");
        assertThat(c.getDescription()).contains("Milk");
    }
    @Test void decorator_chain() {
        Coffee c = new VanillaDecorator(new SugarDecorator(new MilkDecorator(new SimpleCoffee())));
        assertThat(c.getCost()).isEqualByComparingTo("1.85");
        assertThat(c.getDescription()).contains("Milk","Sugar","Vanilla");
    }

    /* ---- Template Method ---- */
    @Test void template_pdf() {
        String report = pdfReport.generate("SalesQ1");
        assertThat(report).contains("PDF").contains("SalesQ1");
    }
    @Test void template_csv() {
        String report = csvReport.generate("SalesQ1");
        assertThat(report).contains("CSV").contains("SalesQ1");
    }

    /* ---- Command ---- */
    @Test void command_appendAndUndo() {
        List<String> doc = new ArrayList<>();
        CommandInvoker invoker = new CommandInvoker();
        invoker.executeCommand(new TextCommands.AppendCommand(doc, "Line1"));
        invoker.executeCommand(new TextCommands.AppendCommand(doc, "Line2"));
        assertThat(doc).containsExactly("Line1","Line2");
        invoker.undoLast();
        assertThat(doc).containsExactly("Line1");
    }
    @Test void command_clear() {
        List<String> doc = new ArrayList<>(List.of("A","B","C"));
        CommandInvoker invoker = new CommandInvoker();
        invoker.executeCommand(new TextCommands.ClearCommand(doc));
        assertThat(doc).isEmpty();
        invoker.undoLast();
        assertThat(doc).containsExactly("A","B","C");
    }

    /* ---- Chain of Responsibility ---- */
    @Test void chain_valid() {
        ValidationHandler chain = buildChain();
        assertThat(chain.handle("hello world")).isEqualTo("OK");
    }
    @Test void chain_null() {
        ValidationHandler chain = buildChain();
        assertThat(chain.handle(null)).contains("FAIL");
    }
    @Test void chain_sqlInjection() {
        ValidationHandler chain = buildChain();
        assertThat(chain.handle("drop table users")).contains("FAIL");
    }

    /* ---- Proxy (AOP) ---- */
    @Test void proxy_createAndGet() {
        userService.createUser("Alice","alice@test.com");
        String result = userService.getUser(1L);
        assertThat(result).isNotEqualTo("NOT_FOUND");
    }

    private ValidationHandler buildChain() {
        NullCheckHandler nullCheck = new NullCheckHandler();
        LengthCheckHandler lengthCheck = new LengthCheckHandler();
        SqlInjectionCheckHandler sqlCheck = new SqlInjectionCheckHandler();
        nullCheck.setNext(lengthCheck);
        lengthCheck.setNext(sqlCheck);
        return nullCheck;
    }
}

