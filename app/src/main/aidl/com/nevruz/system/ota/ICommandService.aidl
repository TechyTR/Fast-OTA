package com.nevruz.system.ota;

interface ICommandService {
    int runCommand(String command, long timeoutSeconds, out String[] output);
    void destroy();
}
