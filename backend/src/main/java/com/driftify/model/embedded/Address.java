package com.driftify.model.embedded;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.Setter;

@Embeddable
@Getter
@Setter
public class Address {
    @Column(nullable = false)
    private String country;

    @Column(nullable = false)
    private String city;

    private String street;

    private String number;

    private String postalCode;
}
