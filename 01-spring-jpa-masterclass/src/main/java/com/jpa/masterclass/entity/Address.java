package com.jpa.masterclass.entity;

import jakarta.persistence.Embeddable;
import java.util.Objects;

/**
 * LESSON: @Embeddable — NOT a separate table.
 * Its fields become columns in the owning entity's table (students).
 * No @Id needed. Always owned by an @Entity.
 * Used for reusable value types: Address, Money, Name, etc.
 */
@Embeddable
public class Address {

    private String street;
    private String city;
    private String state;
    private String zipCode;
    private String country;

    public Address() {}

    public Address(String street, String city, String state, String zipCode, String country) {
        this.street = street; this.city = city; this.state = state;
        this.zipCode = zipCode; this.country = country;
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private String street, city, state, zipCode, country;
        public Builder street(String v) { street = v; return this; }
        public Builder city(String v) { city = v; return this; }
        public Builder state(String v) { state = v; return this; }
        public Builder zipCode(String v) { zipCode = v; return this; }
        public Builder country(String v) { country = v; return this; }
        public Address build() { return new Address(street, city, state, zipCode, country); }
    }

    public String getStreet() { return street; }  public void setStreet(String v) { street = v; }
    public String getCity() { return city; }      public void setCity(String v) { city = v; }
    public String getState() { return state; }    public void setState(String v) { state = v; }
    public String getZipCode() { return zipCode; }public void setZipCode(String v) { zipCode = v; }
    public String getCountry() { return country; }public void setCountry(String v) { country = v; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Address x)) return false;
        return Objects.equals(street, x.street) && Objects.equals(city, x.city)
            && Objects.equals(state, x.state) && Objects.equals(zipCode, x.zipCode)
            && Objects.equals(country, x.country);
    }
    @Override public int hashCode() { return Objects.hash(street, city, state, zipCode, country); }
    @Override public String toString() { return city + ", " + state + " " + zipCode + ", " + country; }
}
