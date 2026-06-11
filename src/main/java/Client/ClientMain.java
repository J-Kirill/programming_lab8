package Client;

import java.io.IOException;

import static Client.ClientIOManager.startCLI;

public class ClientMain {
    public static void main(String[] args) throws IOException {
        if (args.length == 1) {
            startCLI(Integer.parseInt(args[0]));
        } else if (args.length == 5) {
            String sshHost = args[0];
            int sshPort = Integer.parseInt(args[1]);
            String sshUser = args[2];
            String sshPassword = args[3];
            int localPort = Integer.parseInt(args[4]);

            startCLI(sshHost, sshPort, sshUser, sshPassword, localPort);
        } else {
            throw new IllegalArgumentException("Invalid arguments");
        }
    }
}
