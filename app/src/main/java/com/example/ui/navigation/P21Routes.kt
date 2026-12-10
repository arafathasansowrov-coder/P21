package com.example.ui.navigation

object P21Routes {
  const val ROUTE_AUTH = "auth"
  const val ROUTE_HOME = "home"
  const val ROUTE_LOBBY = "lobby"
  const val ROUTE_CREATE = "create"
  const val ROUTE_JOIN = "join"
  const val ROUTE_GAME = "game/{matchId}"
  const val ROUTE_SPECTATE = "spectate/{matchId}"
  const val ROUTE_SUMMARY = "summary/{matchId}"
  const val ROUTE_REPLAY = "replay/{matchId}"
  const val ROUTE_HISTORY = "history"
  const val ROUTE_LEADERBOARD = "leaderboard"
  const val ROUTE_PROFILE = "profile"
  const val ROUTE_FRIENDS = "friends"
  const val ROUTE_NOTIFICATIONS = "notifications"
  const val ROUTE_RULES = "rules"
  const val ROUTE_SETTINGS = "settings"
  const val ROUTE_ADMIN = "admin"

  fun game(matchId: String) = "game/$matchId"
  fun spectate(matchId: String) = "spectate/$matchId"
  fun summary(matchId: String) = "summary/$matchId"
  fun replay(matchId: String) = "replay/$matchId"
}
