# Movement System — Design Exploration

## 01. Initial Approach: Matrix-Based Movement Patterns

The first idea was to represent each piece's movement possibilities using an integer matrix.

Each cell would describe whether a relative position was reachable from the piece's current position.

This approach seemed simple enough for pieces with limited movement ranges.

However, it introduced an important limitation.

**A fixed-size matrix would constrain movement patterns to a predefined range**, making it unsuitable for pieces with unrestricted or board-size-dependent movement, such as rooks and bishops.

## 02. Rethinking the Representation

Instead of describing movement through a fixed grid, I started exploring mathematical rules based on relative coordinates.

Given the piece's current position and a requested destination:

```java
int dRow = targetRow - currentRow;
int dCol = targetCol - currentCol;
```

The movement pattern could determine whether the resulting displacement is valid for that specific piece.

For example:

| Piece | Movement condition |
|---|---|
| Rook | `dRow == 0` or `dCol == 0` |
| Bishop | `abs(dRow) == abs(dCol)` |
| Knight |  `(2, 1)` or `(1, 2)` |
| Queen | Rook or Bishop movement |

*These are preliminary geometric rules, not complete chess move validation.*

## 03. Current Direction

The current exploration focuses on separating:

- Piece-specific movement patterns.
- Board boundaries and occupied positions.
- Game-specific movement restrictions.

The goal is to keep movement definitions independent of board dimensions while allowing different pieces to define their own behavior.

**Status:** Under exploration.