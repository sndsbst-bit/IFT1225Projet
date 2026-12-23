package ca.umontreal.boussole.profil;

import jakarta.persistence.Embeddable;

@Embeddable
public record CoursReussi(String sigle, double credits) {
}
