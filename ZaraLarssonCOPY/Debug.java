package ZaraLarssonCOPY;

import battlecode.common.RobotController;

public class Debug {
    static String indicator;

    static void initTurn() {
        indicator = "";
    }

    static void appendWord(String word) {
        indicator += word;
    }

    static void endTurn(RobotController rc) {
        rc.setIndicatorString(indicator);
    }
}
