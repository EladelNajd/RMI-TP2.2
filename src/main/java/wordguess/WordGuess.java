package wordguess;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface WordGuess extends Remote {
    // Enregistrer un nouveau joueur et obtenir son ID
    int registerPlayer(String pseudo, ClientCallback callback) throws RemoteException;

    // Récupérer la matrice actuelle pour un client
    String[][] getMatrix(int playerId) throws RemoteException;

    // Proposer un mot pour la ligne active
    boolean proposeWord(int playerId, String word) throws RemoteException;

    // Récupérer les scores mis à jour
    String getScores() throws RemoteException;

    // Vérifier si le jeu est terminé
    boolean isGameEnded() throws RemoteException;

    // Obtenir le classement final
    String getFinalRanking() throws RemoteException;
}