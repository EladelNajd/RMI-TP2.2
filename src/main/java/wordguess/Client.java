package wordguess;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.Scanner;

public class Client implements ClientCallback {

    private String pseudo;
    private WordGuess service;
    private int playerId;
    private boolean myTurn = false;
    private int currentLineNumber = -1;

    public Client(String pseudo) {
        this.pseudo = pseudo;
    }

    @Override
    public void onLineActivated(int lineNumber, String indication) throws RemoteException {
        this.currentLineNumber = lineNumber;
        this.myTurn = true;

        System.out.println("\n╔════════════════════════════════════════════╗");
        System.out.println("║  LIGNE " + (lineNumber + 1) + " ACTIVÉE                         ║");
        System.out.println("╚════════════════════════════════════════════╝");
        System.out.println("Indication: " + indication);
        System.out.println("\nVous avez 60 secondes pour répondre!");
        System.out.print("Votre proposition (ou 'skip' pour passer): ");
    }

    @Override
    public void onMatrixUpdated(String[][] matrix) throws RemoteException {
        System.out.println("\n=== MATRICE ACTUELLE ===");
        for (int i = 0; i < 10; i++) {
            System.out.print("Ligne " + (i + 1) + ": ");
            for (int j = 0; j < 10; j++) {
                System.out.print(matrix[i][j] + " ");
            }
            System.out.println();
        }
        System.out.println();
    }

    @Override
    public void onScoresUpdated(String scores) throws RemoteException {
        System.out.println(scores);
    }

    @Override
    public void onGameEnded(String finalRanking) throws RemoteException {
        System.out.println("\n" + finalRanking);
        System.out.println("Merci d'avoir joué! Appuyez sur Entrée pour quitter.");
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        Client client = null;
        ClientCallback clientStub = null;

        try {
            System.out.println("╔════════════════════════════════════════════╗");
            System.out.println("║   JEU DE DEVINETTES DE MOTS - CLIENT      ║");
            System.out.println("╚════════════════════════════════════════════╝\n");

            System.out.print("Entrez votre pseudo: ");
            String pseudo = scanner.nextLine().trim();

            if (pseudo.isEmpty()) {
                pseudo = "Joueur" + System.currentTimeMillis() % 1000;
            }

            // Créer le client
            client = new Client(pseudo);

            // ÉTAPE CRITIQUE: Exporter le client comme objet distant
            clientStub = (ClientCallback) UnicastRemoteObject.exportObject(client, 0);
            System.out.println("✓ Client exporté comme objet distant");

            // Se connecter au registre
            System.out.println("⏳ Connexion au serveur...");
            Registry registry = LocateRegistry.getRegistry("localhost", 1099);
            WordGuess service = (WordGuess) registry.lookup("WordGuessService");
            client.service = service;
            System.out.println("✓ Connexion au registre RMI réussie");

            // S'enregistrer avec le STUB (pas l'objet client!)
            client.playerId = service.registerPlayer(pseudo, clientStub);

            System.out.println("\n✓ Connecté au serveur!");
            System.out.println("✓ Votre ID: " + client.playerId);
            System.out.println("\n⏳ En attente du début de la partie...");

            // Afficher la matrice initiale
            String[][] initialMatrix = service.getMatrix(client.playerId);
            client.onMatrixUpdated(initialMatrix);

            // Boucle principale de jeu
            while (!service.isGameEnded()) {
                if (client.myTurn) {
                    String input = scanner.nextLine().trim();

                    if (!input.isEmpty() && !input.equalsIgnoreCase("skip")) {
                        boolean correct = service.proposeWord(client.playerId, input);

                        if (correct) {
                            System.out.println("✓ CORRECT! +10 points");
                        } else {
                            System.out.println("✗ Incorrect!");
                        }
                    } else if (input.equalsIgnoreCase("skip")) {
                        System.out.println("→ Vous avez passé votre tour");
                    }

                    client.myTurn = false;
                }

                // Petite pause pour éviter la surcharge CPU
                Thread.sleep(100);
            }

            System.out.println("\nAppuyez sur Entrée pour quitter...");
            scanner.nextLine();

            // Nettoyer proprement
            if (clientStub != null) {
                UnicastRemoteObject.unexportObject(client, true);
                System.out.println("✓ Client déconnecté proprement");
            }
            System.exit(0);

        } catch (Exception e) {
            System.err.println("\n❌ Erreur client: " + e.getMessage());
            System.err.println("\nDétails de l'erreur:");
            e.printStackTrace();

            // Essayer de nettoyer en cas d'erreur
            if (client != null && clientStub != null) {
                try {
                    UnicastRemoteObject.unexportObject(client, true);
                } catch (Exception ex) {
                    // Ignorer les erreurs de nettoyage
                }
            }

            System.exit(1);
        } finally {
            scanner.close();
        }
    }
}