package wordguess;

import java.io.*;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;
import java.util.concurrent.*;

public class WordGuessImpl extends UnicastRemoteObject implements WordGuess {

    private String[] words = new String[10];
    private String[] indications = new String[10];
    private String[][] matrix = new String[10][10];
    private Map<Integer, PlayerInfo> players = new ConcurrentHashMap<>();
    private Map<Integer, Integer> scores = new ConcurrentHashMap<>();
    private Map<Integer, Boolean> roundWinners = new HashMap<>();
    private int currentLine = 0;
    private boolean gameEnded = false;
    private int nextPlayerId = 1;
    private Set<Integer> answeredPlayers = new HashSet<>();
    private ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private ScheduledFuture<?> currentRoundTimer;

    private static class PlayerInfo {
        String pseudo;
        ClientCallback callback;

        PlayerInfo(String pseudo, ClientCallback callback) {
            this.pseudo = pseudo;
            this.callback = callback;
        }
    }

    public WordGuessImpl() throws RemoteException {
        super();
        loadWords();
        loadIndications();
        initializeMatrix();

        // Vérifier que les fichiers ont été chargés
        if (words[0] == null || indications[0] == null) {
            throw new RemoteException("Échec du chargement des fichiers words.txt et indications.txt");
        }
    }

    private void loadWords() {
        File file = new File("words.txt");

        try {
            BufferedReader br;

            if (file.exists()) {
                System.out.println("📂 Chargement de words.txt depuis: " + file.getAbsolutePath());
                br = new BufferedReader(new FileReader(file));
            } else {
                InputStream is = getClass().getClassLoader().getResourceAsStream("words.txt");
                if (is == null) {
                    System.err.println("❌ Fichier words.txt introuvable!");
                    System.err.println("Chemins vérifiés:");
                    System.err.println("  - " + new File("words.txt").getAbsolutePath());
                    System.err.println("  - Ressources du classpath");
                    return;
                }
                br = new BufferedReader(new InputStreamReader(is));
            }

            for (int i = 0; i < 10; i++) {
                String word = br.readLine();
                if (word != null && !word.trim().isEmpty()) {
                    words[i] = word.trim().toUpperCase();
                } else {
                    System.err.println("⚠️  Mot manquant à la ligne " + (i + 1));
                }
            }
            br.close();

            long count = Arrays.stream(words).filter(Objects::nonNull).count();
            System.out.println("✓ " + count + "/10 mots chargés avec succès");

        } catch (IOException e) {
            System.err.println("❌ Erreur lors du chargement des mots: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void loadIndications() {
        File file = new File("indications.txt");

        try {
            BufferedReader br;

            if (file.exists()) {
                System.out.println("📂 Chargement de indications.txt depuis: " + file.getAbsolutePath());
                br = new BufferedReader(new FileReader(file));
            } else {
                InputStream is = getClass().getClassLoader().getResourceAsStream("indications.txt");
                if (is == null) {
                    System.err.println("❌ Fichier indications.txt introuvable!");
                    return;
                }
                br = new BufferedReader(new InputStreamReader(is));
            }

            for (int i = 0; i < 10; i++) {
                String indication = br.readLine();
                if (indication != null && !indication.trim().isEmpty()) {
                    indications[i] = indication.trim();
                } else {
                    System.err.println("⚠️  Indication manquante à la ligne " + (i + 1));
                }
            }
            br.close();

            long count = Arrays.stream(indications).filter(Objects::nonNull).count();
            System.out.println("✓ " + count + "/10 indications chargées avec succès");

        } catch (IOException e) {
            System.err.println("❌ Erreur lors du chargement des indications: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void initializeMatrix() {
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                matrix[i][j] = "*";
            }
        }
    }

    @Override
    public synchronized int registerPlayer(String pseudo, ClientCallback callback) throws RemoteException {
        int playerId = nextPlayerId++;
        players.put(playerId, new PlayerInfo(pseudo, callback));
        scores.put(playerId, 0);

        System.out.println("✓ Joueur enregistré: " + pseudo + " (ID: " + playerId + ")");

        if (players.size() == 1) {
            System.out.println("⏱️  Le jeu démarrera dans 5 secondes...");
            scheduler.schedule(() -> {
                try {
                    startGame();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }, 5, TimeUnit.SECONDS);
        }

        return playerId;
    }

    private void startGame() {
        System.out.println("\n╔════════════════════════════════════════════╗");
        System.out.println("║          DÉBUT DU JEU                     ║");
        System.out.println("╚════════════════════════════════════════════╝");
        System.out.println("Nombre de joueurs: " + players.size());
        activateNextLine();
    }

    private void activateNextLine() {
        if (currentLine >= 10) {
            endGame();
            return;
        }

        if (words[currentLine] == null) {
            System.err.println("❌ Mot " + (currentLine + 1) + " est null, fin du jeu");
            endGame();
            return;
        }

        answeredPlayers.clear();
        roundWinners.clear();

        System.out.println("\n" + "=".repeat(50));
        System.out.println("LIGNE " + (currentLine + 1) + "/10 ACTIVÉE");
        System.out.println("=".repeat(50));
        System.out.println("Mot à deviner: " + words[currentLine]);
        System.out.println("Indication: " + (indications[currentLine] != null ? indications[currentLine] : "Aucune indication"));

        String word = words[currentLine];
        if (word.length() >= 3) {
            matrix[currentLine][0] = String.valueOf(word.charAt(0));
            matrix[currentLine][word.length() / 2] = String.valueOf(word.charAt(word.length() / 2));
            matrix[currentLine][word.length() - 1] = String.valueOf(word.charAt(word.length() - 1));
        }

        for (PlayerInfo player : players.values()) {
            try {
                player.callback.onLineActivated(currentLine,
                        indications[currentLine] != null ? indications[currentLine] : "Aucune indication");
                player.callback.onMatrixUpdated(getMatrixCopy());
            } catch (RemoteException e) {
                System.err.println("❌ Erreur lors de la notification du joueur: " + e.getMessage());
            }
        }

        currentRoundTimer = scheduler.schedule(() -> {
            endRound();
        }, 60, TimeUnit.SECONDS);
    }

    @Override
    public synchronized boolean proposeWord(int playerId, String word) throws RemoteException {
        if (gameEnded || currentLine >= 10 || words[currentLine] == null) {
            return false;
        }

        if (answeredPlayers.contains(playerId)) {
            return false;
        }

        answeredPlayers.add(playerId);
        boolean correct = word.trim().equalsIgnoreCase(words[currentLine]);

        PlayerInfo player = players.get(playerId);
        System.out.println("📝 " + player.pseudo + " propose: \"" + word + "\" → " +
                (correct ? "✓ CORRECT" : "✗ INCORRECT"));

        if (correct) {
            scores.put(playerId, scores.get(playerId) + 10);
            roundWinners.put(playerId, true);
        }

        if (answeredPlayers.size() == players.size()) {
            if (currentRoundTimer != null) {
                currentRoundTimer.cancel(false);
            }
            endRound();
        }

        return correct;
    }

    private void endRound() {
        List<String> winners = new ArrayList<>();
        for (Map.Entry<Integer, Boolean> entry : roundWinners.entrySet()) {
            winners.add(players.get(entry.getKey()).pseudo);
        }

        String word = words[currentLine];
        boolean someoneWon = !winners.isEmpty();

        if (word != null) {
            for (int j = 0; j < word.length() && j < 10; j++) {
                matrix[currentLine][j] = String.valueOf(word.charAt(j));
            }
        }

        String suffix = someoneWon ? " (C)" : " (S)";
        System.out.println("\n" + "─".repeat(50));
        System.out.println("🔍 Mot révélé: " + word + suffix);
        if (someoneWon) {
            System.out.println("🏆 Gagnants: " + String.join(", ", winners));
        } else {
            System.out.println("😔 Personne n'a trouvé le mot");
        }
        System.out.println("─".repeat(50));

        notifyAllClients();

        currentLine++;
        scheduler.schedule(() -> activateNextLine(), 3, TimeUnit.SECONDS);
    }

    private void notifyAllClients() {
        String[][] matrixCopy = getMatrixCopy();

        // SOLUTION: Appeler la méthode privée buildScoresString au lieu de getScores()
        String scoresStr = buildScoresString();

        for (PlayerInfo player : players.values()) {
            try {
                player.callback.onMatrixUpdated(matrixCopy);
                player.callback.onScoresUpdated(scoresStr);
            } catch (RemoteException e) {
                System.err.println("❌ Erreur lors de la notification: " + e.getMessage());
            }
        }
    }

    private void endGame() {
        gameEnded = true;
        System.out.println("\n" + "═".repeat(50));
        System.out.println("           FIN DE LA PARTIE");
        System.out.println("═".repeat(50));

        // SOLUTION: Appeler la méthode privée buildFinalRanking au lieu de getFinalRanking()
        String finalRanking = buildFinalRanking();
        System.out.println(finalRanking);

        for (PlayerInfo player : players.values()) {
            try {
                player.callback.onGameEnded(finalRanking);
            } catch (RemoteException e) {
                System.err.println("❌ Erreur lors de la notification de fin: " + e.getMessage());
            }
        }

        scheduler.shutdown();
    }

    @Override
    public String[][] getMatrix(int playerId) throws RemoteException {
        return getMatrixCopy();
    }

    private String[][] getMatrixCopy() {
        String[][] copy = new String[10][10];
        for (int i = 0; i < 10; i++) {
            System.arraycopy(matrix[i], 0, copy[i], 0, 10);
        }
        return copy;
    }

    // Méthode privée pour générer les scores (pas de RemoteException)
    private String buildScoresString() {
        StringBuilder sb = new StringBuilder("\n╔════════════════════════════╗\n");
        sb.append("║         SCORES            ║\n");
        sb.append("╚════════════════════════════╝\n");

        List<Map.Entry<Integer, Integer>> sortedScores = new ArrayList<>(scores.entrySet());
        sortedScores.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        for (Map.Entry<Integer, Integer> entry : sortedScores) {
            PlayerInfo player = players.get(entry.getKey());
            sb.append(String.format("  %-15s %3d pts\n", player.pseudo, entry.getValue()));
        }

        return sb.toString();
    }

    // Méthode RMI publique qui appelle la méthode privée
    @Override
    public String getScores() throws RemoteException {
        return buildScoresString();
    }

    @Override
    public boolean isGameEnded() throws RemoteException {
        return gameEnded;
    }

    // Méthode privée pour générer le classement final (pas de RemoteException)
    private String buildFinalRanking() {
        StringBuilder sb = new StringBuilder("\n╔════════════════════════════╗\n");
        sb.append("║     CLASSEMENT FINAL      ║\n");
        sb.append("╚════════════════════════════╝\n\n");

        List<Map.Entry<Integer, Integer>> sortedScores = new ArrayList<>(scores.entrySet());
        sortedScores.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        int rank = 1;
        for (Map.Entry<Integer, Integer> entry : sortedScores) {
            PlayerInfo player = players.get(entry.getKey());
            String medal = rank == 1 ? "🥇" : rank == 2 ? "🥈" : rank == 3 ? "🥉" : "  ";
            sb.append(String.format("%s %d. %-15s %3d points\n",
                    medal, rank++, player.pseudo, entry.getValue()));
        }

        return sb.toString();
    }

    // Méthode RMI publique qui appelle la méthode privée
    @Override
    public String getFinalRanking() throws RemoteException {
        return buildFinalRanking();
    }
}