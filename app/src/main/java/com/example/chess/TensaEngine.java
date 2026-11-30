package com.example.chess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TensaEngine {

    private static final int PAWN_VALUE = 100;
    private static final int KNIGHT_VALUE = 320;
    private static final int BISHOP_VALUE = 330;
    private static final int ROOK_VALUE = 500;
    private static final int QUEEN_VALUE = 900;
    private static final int KING_VALUE = 20000;

    private static final int[] PAWN_TABLE = {
            0,  0,  0,  0,  0,  0,  0,  0,
           50, 50, 50, 50, 50, 50, 50, 50,
           10, 10, 20, 30, 30, 20, 10, 10,
            5,  5, 10, 25, 25, 10,  5,  5,
            0,  0,  0, 20, 20,  0,  0,  0,
            5, -5,-10,  0,  0,-10, -5,  5,
            5, 10, 10,-20,-20, 10, 10,  5,
            0,  0,  0,  0,  0,  0,  0,  0
    };

    private static final int[] KNIGHTS_TABLE = {
          -50,-40,-30,-30,-30,-30,-40,-50,
          -40,-20,  0,  0,  0,  0,-20,-40,
          -30,  0, 10, 15, 15, 10,  0,-30,
          -30,  5, 15, 20, 20, 15,  5,-30,
          -30,  0, 15, 20, 20, 15,  0,-30,
          -30,  5, 10, 15, 15, 10,  5,-30,
          -40,-20,  0,  5,  5,  0,-20,-40,
          -50,-40,-30,-30,-30,-30,-40,-50
    };

    private static final int[] BISHOPS_TABLE = {
          -20,-10,-10,-10,-10,-10,-10,-20,
          -10,  0,  0,  0,  0,  0,  0,-10,
          -10,  0,  5, 10, 10,  5,  0,-10,
          -10,  5,  5, 10, 10,  5,  5,-10,
          -10,  0, 10, 10, 10, 10,  0,-10,
          -10, 10, 10, 10, 10, 10, 10,-10,
          -10,  5,  0,  0,  0,  0,  5,-10,
          -20,-10,-10,-10,-10,-10,-10,-20
    };

    private static final int[] ROOKS_TABLE = {
            0,  0,  0,  0,  0,  0,  0,  0,
            5, 10, 10, 10, 10, 10, 10,  5,
           -5,  0,  0,  0,  0,  0,  0, -5,
           -5,  0,  0,  0,  0,  0,  0, -5,
           -5,  0,  0,  0,  0,  0,  0, -5,
           -5,  0,  0,  0,  0,  0,  0, -5,
           -5,  0,  0,  0,  0,  0,  0, -5,
            0,  0,  0,  5,  5,  0,  0,  0
    };

    private static final int[] QUEENS_TABLE = {
          -20,-10,-10, -5, -5,-10,-10,-20,
          -10,  0,  0,  0,  0,  0,  0,-10,
          -10,  0,  5,  5,  5,  5,  0,-10,
           -5,  0,  5,  5,  5,  5,  0, -5,
            0,  0,  5,  5,  5,  5,  0, -5,
          -10,  5,  5,  5,  5,  5,  0,-10,
          -10,  0,  5,  0,  0,  0,  0,-10,
          -20,-10,-10, -5, -5,-10,-10,-20
    };

    private static final int[] KING_TABLE = {
          -30,-40,-40,-50,-50,-40,-40,-30,
          -30,-40,-40,-50,-50,-40,-40,-30,
          -30,-40,-40,-50,-50,-40,-40,-30,
          -30,-40,-40,-50,-50,-40,-40,-30,
          -20,-30,-30,-40,-40,-30,-30,-20,
          -10,-20,-20,-20,-20,-20,-20,-10,
           20, 20,  0,  0,  0,  0, 20, 20,
           20, 30, 10,  0,  0, 10, 30, 20
    };

    public static int evaluateBoard(char[][] board) {
        int score = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                char p = board[r][c];
                if (p == '.') continue;

                boolean isWhite = Character.isUpperCase(p);
                int pieceVal = getPieceValue(p);
                int posBonus = getPositionalBonus(p, r, c);

                if (isWhite) {
                    score += (pieceVal + posBonus);
                } else {
                    score -= (pieceVal + posBonus);
                }
            }
        }
        return score;
    }

    private static int getPieceValue(char p) {
        switch (Character.toLowerCase(p)) {
            case 'p': return PAWN_VALUE;
            case 'n': return KNIGHT_VALUE;
            case 'b': return BISHOP_VALUE;
            case 'r': return ROOK_VALUE;
            case 'q': return QUEEN_VALUE;
            case 'k': return KING_VALUE;
            default: return 0;
        }
    }

    private static int getPositionalBonus(char p, int row, int col) {
        boolean isWhite = Character.isUpperCase(p);
        int r = isWhite ? row : (7 - row);
        int idx = r * 8 + col;

        switch (Character.toLowerCase(p)) {
            case 'p': return PAWN_TABLE[idx];
            case 'n': return KNIGHTS_TABLE[idx];
            case 'b': return BISHOPS_TABLE[idx];
            case 'r': return ROOKS_TABLE[idx];
            case 'q': return QUEENS_TABLE[idx];
            case 'k': return KING_TABLE[idx];
            default: return 0;
        }
    }

    // Главный поиск лучших ходов гроссмейстерского уровня (Alpha-Beta + Quiescence)
    public static int[] findBestMove(MainActivity game, char[][] board, boolean isWhiteTurn, int depth) {
        List<int[]> legalMoves = game.getAllLegalMoves(isWhiteTurn);
        if (legalMoves.isEmpty()) return null;

        // Сортировка: сперва взятия ценных фигур
        Collections.sort(legalMoves, (m1, m2) -> {
            int cap1 = getPieceValue(board[m1[2]][m1[3]]);
            int cap2 = getPieceValue(board[m2[2]][m2[3]]);
            return Integer.compare(cap2, cap1);
        });

        int bestScore = isWhiteTurn ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        int[] bestMove = legalMoves.get(0);

        int alpha = Integer.MIN_VALUE;
        int beta = Integer.MAX_VALUE;

        for (int[] move : legalMoves) {
            char[][] newBoard = copyBoard(board);
            makeSimulatedMove(newBoard, move);

            int score = minimax(game, newBoard, depth - 1, alpha, beta, !isWhiteTurn);

            if (isWhiteTurn) {
                if (score > bestScore) {
                    bestScore = score;
                    bestMove = move;
                }
                alpha = Math.max(alpha, score);
            } else {
                if (score < bestScore) {
                    bestScore = score;
                    bestMove = move;
                }
                beta = Math.min(beta, score);
            }

            if (beta <= alpha) {
                break;
            }
        }

        return bestMove;
    }

    private static int minimax(MainActivity game, char[][] board, int depth, int alpha, int beta, boolean isWhiteTurn) {
        if (depth <= 0) {
            return quiescenceSearch(game, board, alpha, beta, isWhiteTurn, 3);
        }

        List<int[]> legalMoves = game.getAllLegalMoves(isWhiteTurn);
        if (legalMoves.isEmpty()) {
            if (game.isKingInCheck(isWhiteTurn)) {
                return isWhiteTurn ? (-100000 + depth) : (100000 - depth); // Самый короткий путь к мату
            }
            return 0; // Пат
        }

        // Сортировка ходов
        Collections.sort(legalMoves, (m1, m2) -> {
            int cap1 = getPieceValue(board[m1[2]][m1[3]]);
            int cap2 = getPieceValue(board[m2[2]][m2[3]]);
            return Integer.compare(cap2, cap1);
        });

        if (isWhiteTurn) {
            int maxEval = Integer.MIN_VALUE;
            for (int[] move : legalMoves) {
                char[][] newBoard = copyBoard(board);
                makeSimulatedMove(newBoard, move);

                int eval = minimax(game, newBoard, depth - 1, alpha, beta, false);
                maxEval = Math.max(maxEval, eval);
                alpha = Math.max(alpha, eval);

                if (beta <= alpha) break;
            }
            return maxEval;
        } else {
            int minEval = Integer.MAX_VALUE;
            for (int[] move : legalMoves) {
                char[][] newBoard = copyBoard(board);
                makeSimulatedMove(newBoard, move);

                int eval = minimax(game, newBoard, depth - 1, alpha, beta, true);
                minEval = Math.min(minEval, eval);
                beta = Math.min(beta, eval);

                if (beta <= alpha) break;
            }
            return minEval;
        }
    }

    // Затихающий поиск (Quiescence Search) — предотвращает просмотры при разменах фигур
    private static int quiescenceSearch(MainActivity game, char[][] board, int alpha, int beta, boolean isWhiteTurn, int maxDepth) {
        int standPat = evaluateBoard(board);

        if (isWhiteTurn) {
            if (standPat >= beta) return beta;
            if (alpha < standPat) alpha = standPat;
        } else {
            if (standPat <= alpha) return alpha;
            if (beta > standPat) beta = standPat;
        }

        if (maxDepth <= 0) return standPat;

        List<int[]> legalMoves = game.getAllLegalMoves(isWhiteTurn);
        List<int[]> captures = new ArrayList<>();
        for (int[] m : legalMoves) {
            if (board[m[2]][m[3]] != '.') {
                captures.add(m);
            }
        }

        if (captures.isEmpty()) {
            return standPat;
        }

        Collections.sort(captures, (m1, m2) -> {
            int cap1 = getPieceValue(board[m1[2]][m1[3]]);
            int cap2 = getPieceValue(board[m2[2]][m2[3]]);
            return Integer.compare(cap2, cap1);
        });

        if (isWhiteTurn) {
            for (int[] move : captures) {
                char[][] newBoard = copyBoard(board);
                makeSimulatedMove(newBoard, move);
                int score = quiescenceSearch(game, newBoard, alpha, beta, false, maxDepth - 1);
                if (score >= beta) return beta;
                if (score > alpha) alpha = score;
            }
            return alpha;
        } else {
            for (int[] move : captures) {
                char[][] newBoard = copyBoard(board);
                makeSimulatedMove(newBoard, move);
                int score = quiescenceSearch(game, newBoard, alpha, beta, true, maxDepth - 1);
                if (score <= alpha) return alpha;
                if (score < beta) beta = score;
            }
            return beta;
        }
    }

    private static void makeSimulatedMove(char[][] board, int[] move) {
        int fromR = move[0];
        int fromC = move[1];
        int toR = move[2];
        int toC = move[3];

        char piece = board[fromR][fromC];

        if (piece == 'P' && toR == 0) piece = 'Q';
        if (piece == 'p' && toR == 7) piece = 'q';

        board[toR][toC] = piece;
        board[fromR][fromC] = '.';
    }

    private static char[][] copyBoard(char[][] src) {
        char[][] dest = new char[8][8];
        for (int i = 0; i < 8; i++) {
            System.arraycopy(src[i], 0, dest[i], 0, 8);
        }
        return dest;
    }
}
