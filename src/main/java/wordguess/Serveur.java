package wordguess;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class Serveur {
    public static void main(String[] args) {
        try {
            // Créer l'implémentation du service
            WordGuessImpl wordGuess = new WordGuessImpl();

            // Récupérer le registre
            Registry registry = LocateRegistry.getRegistry(1099);

            // Lier l'objet distant
            registry.rebind("WordGuessService", wordGuess);

            System.out.println("✓ Serveur WordGuess démarré");
            System.out.println("✓ Service lié sous le nom 'WordGuessService'");
            System.out.println("✓ En attente des joueurs...");
            System.out.println("\nLe jeu démarrera automatiquement 5 secondes après la connexion du premier joueur.");

        } catch (Exception e) {
            System.err.println("Erreur du serveur: " + e.getMessage());
            e.printStackTrace();
        }
    }
}