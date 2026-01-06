package SqueakTesting;

import battlecode.common.GameActionException;
import battlecode.common.RobotController;

import java.util.Random;

public abstract class Robot {
    RobotController rc;
    Random rng;

    public Robot(RobotController rc) throws GameActionException {
        this.rc = rc;
        rng = new Random(rc.getID());
    }

    abstract void play() throws GameActionException;

    void initTurn() throws GameActionException {
    }

    void endTurn() throws GameActionException {
    }
}
