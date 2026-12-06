package com.seekerpulse

import com.seekerpulse.core.CoinGeckoParser
import com.seekerpulse.core.FiatCurrency
import com.seekerpulse.core.RugRiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CoinGeckoParserTest {

    private val nowMs = Instant.parse("2026-12-06T12:00:00Z").toEpochMilli()

    @Test
    fun parsesGeckoTerminalTrendingPoolsAndJoinsIncludedTokens() {
        val sampleJson = """
            {
              "data": [
                {
                  "id": "solana_5zpyutJu9ee6jFymDGoK7F6S5Kczqtc9FomP3ueKuyA9",
                  "type": "pool",
                  "attributes": {
                    "address": "5zpyutJu9ee6jFymDGoK7F6S5Kczqtc9FomP3ueKuyA9",
                    "name": "Bonk / SOL",
                    "base_token_price_usd": "0.00000174",
                    "pool_created_at": "2026-05-01T00:00:04Z",
                    "fdv_usd": "153531308.94",
                    "reserve_in_usd": "673538.29",
                    "price_change_percentage": { "h1": "1.2", "h24": "5.4" },
                    "volume_usd": { "h24": "298424.47" },
                    "transactions": { "h24": { "buys": 7477, "sells": 7687, "buyers": 1052, "sellers": 1175 } }
                  },
                  "relationships": {
                    "base_token": { "data": { "id": "solana_DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", "type": "token" } },
                    "dex": { "data": { "id": "orca", "type": "dex" } }
                  }
                }
              ],
              "included": [
                {
                  "id": "solana_DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
                  "type": "token",
                  "attributes": {
                    "address": "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
                    "name": "Bonk",
                    "symbol": "BONK"
                  }
                }
              ]
            }
        """.trimIndent()

        val pools = CoinGeckoParser.parseTrendingPools(sampleJson, nowEpochMs = nowMs)
        assertEquals(1, pools.size)
        val p = pools.first()
        assertEquals("BONK", p.baseSymbol)
        assertEquals("DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", p.baseMint)
        assertEquals("orca", p.dexId)
        assertEquals(0.00000174, p.priceUsd, 1e-12)
        assertEquals(673538.29, p.liquidityUsd, 1e-2)
        assertEquals(RugRiskLevel.SAFE, p.riskReport.level)
    }

    @Test
    fun parsesGeckoTerminalTokenBriefWithTopPool() {
        val sampleJson = """
            {
              "data": {
                "id": "solana_DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
                "type": "token",
                "attributes": {
                  "address": "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
                  "name": "Bonk",
                  "symbol": "Bonk",
                  "decimals": 5,
                  "price_usd": "0.00000174",
                  "fdv_usd": "153372015.6",
                  "total_reserve_in_usd": "1256699.89",
                  "volume_usd": { "h24": "653380.29" }
                }
              },
              "included": [
                {
                  "id": "solana_5zpyutJu9ee6jFymDGoK7F6S5Kczqtc9FomP3ueKuyA9",
                  "type": "pool",
                  "attributes": {
                    "address": "5zpyutJu9ee6jFymDGoK7F6S5Kczqtc9FomP3ueKuyA9",
                    "name": "Bonk / SOL",
                    "pool_created_at": "2026-05-01T00:00:04Z",
                    "price_change_percentage": { "h24": "-1.1" },
                    "transactions": { "h24": { "buys": 7477, "sells": 7687 } }
                  },
                  "relationships": { "dex": { "data": { "id": "orca", "type": "dex" } } }
                }
              ]
            }
        """.trimIndent()

        val brief = CoinGeckoParser.parseTokenBrief(
            json = sampleJson,
            mintFallback = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
            rpcAudit = null,
            nowEpochMs = nowMs,
        )
        assertEquals("Bonk", brief.symbol)
        assertEquals(5, brief.decimals)
        assertEquals("orca", brief.dexId)
        assertEquals(-1.1, brief.change24hPct, 1e-6)
        assertEquals(1256699.89, brief.totalReserveUsd, 1e-2)
    }

    @Test
    fun parsesCoinGeckoSimpleMultiFiatPrices() {
        val sampleJson = """
            {
              "solana": {
                "usd": 58.79,
                "usd_24h_change": 2.31,
                "vnd": 1533784,
                "eur": 54.29,
                "jpy": 9449.02
              }
            }
        """.trimIndent()

        val map = CoinGeckoParser.parseSimplePrices(sampleJson)
        val sol = map["solana"]
        assertNotNull(sol)
        assertEquals(58.79, sol!!.prices[FiatCurrency.USD]!!, 1e-6)
        assertEquals(1533784.0, sol.prices[FiatCurrency.VND]!!, 1e-6)
        assertEquals(54.29, sol.prices[FiatCurrency.EUR]!!, 1e-6)
        assertEquals(9449.02, sol.prices[FiatCurrency.JPY]!!, 1e-6)
        assertEquals(2.31, sol.change24hPct, 1e-6)
    }

    @Test
    fun parsesSolanaRpcBalanceBlockhashAndMintAudit() {
        val balJson = """{"jsonrpc":"2.0","result":{"context":{"slot":1},"value":1500000000},"id":1}"""
        assertEquals(1.5, CoinGeckoParser.parseSolanaRpcBalanceSol(balJson), 1e-9)

        val bhJson = """{"jsonrpc":"2.0","result":{"value":{"blockhash":"JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"}},"id":1}"""
        assertEquals("JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN", CoinGeckoParser.parseSolanaRpcLatestBlockhash(bhJson))

        val mintJson = """
            {
              "jsonrpc": "2.0",
              "result": {
                "value": {
                  "owner": "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA",
                  "data": {
                    "parsed": {
                      "type": "mint",
                      "info": {
                        "decimals": 5,
                        "freezeAuthority": null,
                        "mintAuthority": null,
                        "supply": "100000000"
                      }
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val audit = CoinGeckoParser.parseSolanaRpcMintAudit(mintJson, "Solana Mainnet RPC")
        assertNotNull(audit)
        assertFalse(audit!!.mintAuthorityActive!!)
        assertFalse(audit.freezeAuthorityActive!!)
        assertFalse(audit.isToken2022)
        assertEquals(1000.0, audit.supplyUi!!, 1e-6)
    }

    @Test
    fun parsesSolanaRpcTokenAccountsFilteringZeroBalances() {
        val accountsJson = """
            {
              "jsonrpc": "2.0",
              "result": {
                "value": [
                  {
                    "account": {
                      "data": {
                        "parsed": {
                          "info": {
                            "mint": "SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3",
                            "tokenAmount": { "uiAmount": 420.5, "decimals": 6 }
                          }
                        }
                      }
                    }
                  },
                  {
                    "account": {
                      "data": {
                        "parsed": {
                          "info": {
                            "mint": "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
                            "tokenAmount": { "uiAmount": 0.0, "decimals": 5 }
                          }
                        }
                      }
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val holdings = CoinGeckoParser.parseSolanaRpcTokenAccounts(accountsJson, isToken2022 = true)
        assertEquals(1, holdings.size)
        assertEquals("SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3", holdings.first().mint)
        assertTrue(holdings.first().isToken2022)
        assertEquals(420.5, holdings.first().uiAmount, 1e-6)
    }
}
