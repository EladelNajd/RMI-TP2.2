package wordguess;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class ServeurDeNom {
    public static void main(String[] args) {
        try {
            // Créer le registre RMI sur le port 1099
            Registry registry = LocateRegistry.createRegistry(1099);
            System.out.println("✓ Registre RMI créé sur le port 1099");
            System.out.println("✓ Serveur de noms en attente...");

            // Garder le serveur actif
            Thread.currentThread().join();

        } catch (Exception e) {
            System.err.println("Erreur du serveur de noms: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
