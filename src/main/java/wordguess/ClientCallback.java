package wordguess;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface ClientCallback extends Remote {
    // Recevoir la notification d'une nouvelle ligne active
    void onLineActivated(int lineNumber, String indication) throws RemoteException;

    // Recevoir la mise à jour de la matrice
    void onMatrixUpdated(String[][] matrix) throws RemoteException;

    // Recevoir la mise à jour des scores
    void onScoresUpdated(String scores) throws RemoteException;

    // Notification de fin de jeu
    void onGameEnded(String finalRanking) throws RemoteException;
}