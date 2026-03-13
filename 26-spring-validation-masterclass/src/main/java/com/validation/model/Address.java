package com.validation.model;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.*;

/**
 * Embedded address — demonstrates @Valid on nested object fields.
 * All constraints are applied when the parent is validated with @Valid.
 */
@Embeddable
public class Address {

    @NotBlank(message = "Street is required")
    @Size(max = 100, message = "Street must not exceed 100 characters")
    private String street;

    @NotBlank(message = "City is required")
    @Size(max = 50, message = "City must not exceed 50 characters")
    private String city;

    @NotBlank(message = "State is required")
    @Size(min = 2, max = 2, message = "State must be a 2-letter code")
    private String state;

    @NotBlank(message = "Zip code is required")
    @Pattern(regexp = "^\\d{5}(-\\d{4})?$", message = "Zip code must be 5 digits or 5+4 format")
    private String zipCode;

    @NotBlank(message = "Country is required")
    @Size(min = 2, max = 2, message = "Country must be ISO 2-letter code")
    private String country;

    public Address() {}

    public Address(String street, String city, String state, String zipCode, String country) {
        this.street  = street;
        this.city    = city;
        this.state   = state;
        this.zipCode = zipCode;
        this.country = country;
    }

    public String getStreet()  { return street; }
    public void setStreet(String street) { this.street = street; }

    public String getCity()    { return city; }
    public void setCity(String city) { this.city = city; }

    public String getState()   { return state; }
    public void setState(String state) { this.state = state; }

    public String getZipCode() { return zipCode; }
    public void setZipCode(String zipCode) { this.zipCode = zipCode; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
}
