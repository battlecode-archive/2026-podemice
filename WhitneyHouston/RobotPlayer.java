package WhitneyHouston;

import battlecode.common.*;

import java.util.Random;

public class RobotPlayer {
    static int turnCount = 0;
    static Random rng;

    /** Array containing all the possible movement directions. */
    static final Direction[] directions = {
            Direction.NORTH,
            Direction.NORTHEAST,
            Direction.EAST,
            Direction.SOUTHEAST,
            Direction.SOUTH,
            Direction.SOUTHWEST,
            Direction.WEST,
            Direction.NORTHWEST,
    };

    static Robot r;
    @SuppressWarnings("unused")
    public static void run(RobotController rc) throws GameActionException {
        rng = new Random(rc.getID());

        if (rc.getType() == UnitType.BABY_RAT) {
            r = new BabyRat(rc);
        } else if (rc.getType() == UnitType.RAT_KING) {
            r = new RatKing(rc);
        } else { // PANIC! Shouldn't reach
            return;
        }

        int turn = -1;
        while (true) {
            try {
                turnCount += 1;
                turn = rc.getRoundNum();

                r.initTurn();
                r.play();
                r.endTurn();
            } catch (GameActionException e) {
//                System.out.println("GameActionException");
//                e.printStackTrace();
            } catch (Exception e) {
//                System.out.println("Exception");
//                e.printStackTrace();
                Debug.endTurn(rc);
            } finally {
                if (rc.getRoundNum() == turn) // if we ran out of bytecode, start next turn immediately
                    Clock.yield();
            }
        }
    }
}
