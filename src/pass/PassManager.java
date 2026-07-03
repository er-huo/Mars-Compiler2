package pass;

import CLI.CompileSession;

import java.util.ArrayList;

public class PassManager {
    private CompileSession session;


    public PassManager(CompileSession session) {
        this.session = session;
        Pass.setSession(session);
    }


}
