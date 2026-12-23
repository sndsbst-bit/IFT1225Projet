package ca.umontreal.boussole.catalogue;

import java.util.List;

public record Segment(String id, String nom, List<Bloc> blocs) {
}
