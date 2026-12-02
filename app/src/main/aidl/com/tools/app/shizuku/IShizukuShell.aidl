package com.tools.app.shizuku;

// Runs one of a fixed list of commands with adb's (shell) rights, inside Shizuku's short-lived user service.
interface IShizukuShell {
    // Shizuku calls this to stop the service.
    void destroy() = 16777114;
    // [command] is one of ShizukuShell's ids, never a command line: nothing else can be run.
    String run(int command) = 1;
}
