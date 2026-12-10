package com.littlesquares.game;

import com.littlesquares.game.JwtTokens.GamePrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/games")
@CrossOrigin(origins = "*")
public class GameController {
    private final GameRepository games;
    private final PlayerRepository players;
    private final JwtTokens jwtTokens;

    public GameController(GameRepository games, PlayerRepository players, JwtTokens jwtTokens) {
        this.games = games;
        this.players = players;
        this.jwtTokens = jwtTokens;
    }

    @PostMapping
    public GameView start(@RequestHeader(value = "Authorization", required = false) String authorization) {
        GamePrincipal player = jwtTokens.authenticate(authorization);
        ensurePlayer(player);
        return view(games.save(new GameRecord(UUID.fromString(player.id()))));
    }

    @GetMapping
    public List<GameView> list(@RequestHeader(value = "Authorization", required = false) String authorization) {
        GamePrincipal player = jwtTokens.authenticate(authorization);
        return games.findTop10ByPlayerIdOrderByCreatedAtDesc(UUID.fromString(player.id()))
                .stream().map(GameController::view).toList();
    }

    @PostMapping("/{gameId}/moves")
    public GameView move(@RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable UUID gameId, @Valid @RequestBody MoveRequest request) {
        GamePrincipal player = jwtTokens.authenticate(authorization);
        GameRecord game = games.findByIdAndPlayerId(gameId, UUID.fromString(player.id()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found."));
        if (!"ACTIVE".equals(game.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This game is already finished.");
        }
        if (game.getBoard().charAt(request.cell()) != '.') {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That square is already occupied.");
        }

        String board = GameRules.withMove(game.getBoard(), request.cell(), 'X');
        String status = GameRules.status(board);
        if ("ACTIVE".equals(status)) {
            board = GameRules.computerMove(board);
            status = GameRules.status(board);
        }
        game.setBoard(board);
        game.setStatus(status);
        return view(games.save(game));
    }

    private void ensurePlayer(GamePrincipal principal) {
        UUID id = UUID.fromString(principal.id());
        if (!players.existsById(id)) {
            players.save(new PlayerProfile(id, principal.email(), principal.displayName(), Instant.now()));
        }
    }

    private static GameView view(GameRecord game) {
        return new GameView(game.getId().toString(), game.getBoard(), game.getStatus());
    }

    public record MoveRequest(@Min(0) @Max(8) int cell) {
    }

    public record GameView(String id, String board, String status) {
    }
}
