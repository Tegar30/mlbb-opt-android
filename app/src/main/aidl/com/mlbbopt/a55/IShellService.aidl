package com.mlbbopt.a55;

interface IShellService {
    String exec(String command);
    int getUid();
    void destroy();
}
