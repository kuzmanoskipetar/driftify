package com.driftify.car.listing.model.embedded;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Address {
    @Column(nullable = false)
    private String country;

    @Column(nullable = false)
    private String city;

    private String street;

    private String number;

    private String postalCode;
}
