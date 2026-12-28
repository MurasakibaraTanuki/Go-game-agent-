package org.gomasters.mobile;

import java.io.IOException;

public final class GoEngineTest {
    public static void main(String[] args) throws IOException {
        GoEngine.Evaluation sample=GoEngine.Evaluation.parse("symmetry 0\nwhiteLoss 0.64"+
            "\nnoResult 0.01\nwhiteLead -4.5\nwhiteWin 0.35\npolicy NAN");
        if(sample.blackWin!=.64||sample.whiteWin!=.35||sample.whiteLead!=-4.5)
            throw new AssertionError("Unexpected KataGo evaluation");
        try {
            GoEngine.Evaluation.parse("whiteLoss 0.5 whiteWin 0.5");
            throw new AssertionError("Incomplete KataGo evaluation accepted");
        } catch(IOException expected) {}
        if(GoEngine.threads(1)!=1||GoEngine.threads(4)!=2||GoEngine.threads(8)!=4||GoEngine.threads(12)!=4)
            throw new AssertionError("Unexpected thread count");
        if(GoEngine.tolerance("1d")!=8||GoEngine.tolerance("5k")!=12||GoEngine.tolerance("10k")!=18||
            GoEngine.tolerance("15k")!=30||!Double.isInfinite(GoEngine.tolerance("16k")))
            throw new AssertionError("Unexpected tolerance");
        System.out.println("GoEngine evaluation tests passed");
    }
}
