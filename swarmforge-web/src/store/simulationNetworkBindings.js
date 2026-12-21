import { formatSimCalendarTime, formatSimRelativeTime } from '../utils/timeUtils'

/**
 * Reactive Network Client Event Binding
 * Binds incoming gRPC/WebSocket updates from networkClient to the Zustand simulation store.
 */
export function bindNetworkToStore(useSimulationStore, networkClient) {
    networkClient.onStateChange((netState) => {
        const patch = {}
        if (netState.isConnected !== undefined) {
            patch.connected = Boolean(netState.isConnected)
            if (netState.text) {
                patch.serverStatusText = netState.text
            } else if (!netState.isConnected) {
                patch.serverStatusText = 'Hors ligne'
            } else if (netState.host) {
                patch.serverStatusText = `● Connecté (${netState.host}:${netState.port})`
            }
        }
        if (netState.pingMs !== undefined) {
            patch.pingMs = netState.pingMs
        }
        if (Object.keys(patch).length > 0) {
            useSimulationStore.setState(patch)
        }
    })

    networkClient.onEventLog((evt) => {
        useSimulationStore.getState().addEventLog(evt)
    })

    networkClient.onServerScenariosReceived((scenarios) => {
        if (scenarios && Array.isArray(scenarios)) {
            useSimulationStore.setState({ serverScenarios: scenarios })
        }
    })

    networkClient.onLobbyStateReceived((lobbyState) => {
        if (lobbyState) {
            useSimulationStore.setState({
                lobbyStatus: lobbyState.status || 'LOBBY_WAITING',
                selectedServerScenarioId: lobbyState.selectedScenarioId || 'ACAD_01_LEVY_BROWNIAN',
                lobbyPlayers: lobbyState.players || []
            })
        }
    })

    networkClient.onScenarioReceived((scenario) => {
        if (scenario) {
            useSimulationStore.setState(state => ({
                selectedWorldPresetId: scenario.worldPresetId || state.selectedWorldPresetId,
                selectedWeatherPresetId: scenario.weatherPresetId || state.selectedWeatherPresetId,
                startDateTime: scenario.startDateTime || state.startDateTime,
                masterSeed: scenario.masterSeed ?? state.masterSeed,
                stepSeconds: scenario.stepSeconds ?? state.stepSeconds,
                maxDuration: scenario.maxDurationSeconds ?? state.maxDuration,
                speciesCards: scenario.speciesCards || state.speciesCards,
                colonies: scenario.colonies || state.colonies,
                nests: scenario.nests || state.nests,
                isScenarioApplied: true
            }))
            useSimulationStore.getState().addEventLog({
                severity: 'INFO',
                type: 'SYSTEM',
                source: 'SwarmForge Server',
                sourceKey: 'sourceEngine',
                message: `Scénario reçu du serveur hôte (${scenario.speciesCards?.length || 0} espèces configurées).`
            })
        }
    })

    networkClient.onSimulationUpdate((update) => {
        const state = useSimulationStore.getState()
        const newTick = update.tick !== undefined ? Number(update.tick) : (state.ticks + 1)
        const newSimTime = update.simTimeSeconds !== undefined ? Number(update.simTimeSeconds) : (newTick * (state.stepSeconds || 0.05))
        const calendarTime = formatSimCalendarTime(state.startDateTime, newSimTime)
        const relativeTime = formatSimRelativeTime(newSimTime)

        // Merge delta-compressed individuals by ID so stationary ants persist across frames
        let updatedAnts = state.ants
        if ((update.individuals && Array.isArray(update.individuals)) || (update.removedIds && Array.isArray(update.removedIds))) {
            const antById = new Map()
            for (let i = 0; i < state.ants.length; i++) {
                antById.set(state.ants[i].id, state.ants[i])
            }
            const colonyById = new Map()
            for (let i = 0; i < state.colonies.length; i++) {
                colonyById.set(state.colonies[i].id, state.colonies[i])
            }
            if (Array.isArray(update.removedIds)) {
                for (let i = 0; i < update.removedIds.length; i++) {
                    antById.delete(update.removedIds[i])
                }
            }
            if (Array.isArray(update.individuals)) {
                for (let i = 0; i < update.individuals.length; i++) {
                    const ind = update.individuals[i]
                    if (ind.alive === false) {
                        antById.delete(ind.id)
                        continue
                    }
                    const existing = antById.get(ind.id)
                    const colony = colonyById.get(ind.colonyId)
                    const posX = ind.position?.x ?? ind.x ?? ind.posX ?? existing?.x ?? 50
                    const posY = ind.position?.y ?? ind.y ?? ind.posY ?? existing?.y ?? 0.1
                    const posZ = ind.position?.z ?? ind.z ?? ind.posZ ?? existing?.z ?? 50
                    const caste = ind.caste || ind.currentAction || existing?.caste || 'WORKER'
                    const job = ind.job || existing?.job || 'FORAGER'

                    antById.set(ind.id, {
                        ...existing,
                        id: ind.id,
                        colonyId: ind.colonyId || existing?.colonyId || 'col_1',
                        colonyName: ind.colonyName || colony?.name || existing?.colonyName || 'Colonie',
                        species: ind.species || existing?.species || 'Formica fusca',
                        caste: caste,
                        job: job,
                        x: posX,
                        y: posY,
                        z: posZ,
                        heading: ind.heading ?? existing?.heading ?? 0,
                        speedMms: ind.speedMms ?? existing?.speedMms ?? 20.0,
                        health: ind.health ?? existing?.health ?? 100,
                        energy: ind.energy ?? existing?.energy ?? 100,
                        carriedItem: ind.carriedItem ?? existing?.carriedItem ?? 'NONE',
                        task: (ind.task ?? existing?.task) || (job === 'FORAGER' ? 'Fourragement' : (job === 'GUARD' ? 'Garde' : 'Activité en cours')),
                        color: ind.color || colony?.color || existing?.color || '#38bdf8'
                    })
                }
            }
            updatedAnts = Array.from(antById.values())
        }

        // Parse food sources from server
        let updatedFoodSources = state.foodSources
        if (update.food && Array.isArray(update.food)) {
            updatedFoodSources = update.food.map((f, i) => ({
                id: f.id || `food_srv_${i}`,
                x: f.position?.x ?? f.x ?? f.posX ?? 50,
                y: f.position?.y ?? f.y ?? f.posY ?? 0.2,
                z: f.position?.z ?? f.z ?? f.posZ ?? 50,
                quantity: f.quantity ?? f.amount ?? 100,
                amount: f.quantity ?? f.amount ?? 100,
                type: f.type || 'SUGAR',
                name: f.type === 'SUGAR' ? 'Miellat / Sucre' : (f.type === 'SEEDS' ? 'Graines' : (f.type === 'PREY' ? 'Proie' : 'Eau'))
            }))
        }

        // Parse environment from server
        let updatedEnv = state.environment
        if (update.environment) {
            updatedEnv = {
                ...state.environment,
                temperature: update.environment.temperature ?? state.environment.temperature,
                humidity: update.environment.humidity ?? state.environment.humidity,
                windSpeed: update.environment.windSpeed ?? update.environment.wind ?? state.environment.windSpeed,
                weatherState: update.environment.weatherState ?? update.environment.weather ?? (update.environment.rainIntensity > 0 ? 'RAIN' : 'CLEAR'),
                season: update.environment.season ?? state.environment.season,
                lightLevel: update.environment.lightLevel ?? update.environment.light ?? state.environment.lightLevel,
                timeOfDay: update.environment.timeOfDay ?? state.environment.timeOfDay
            }
        }

        // Parse nests if provided
        let updatedNests = state.nests
        if (update.nests && Array.isArray(update.nests)) {
            updatedNests = update.nests.map(n => {
                const chambers = (n.chambers || []).map(ch => ({
                    id: ch.id,
                    name: ch.id,
                    type: ch.type || 'QUEEN',
                    x: ch.position?.x ?? ch.x ?? 50,
                    y: ch.position?.y ?? ch.y ?? -1.2,
                    z: ch.position?.z ?? ch.z ?? 50,
                    radius: 1.2
                }))
                const chamberMap = new Map(chambers.map(c => [c.id, c]))
                const rootX = n.x ?? chambers[0]?.x ?? 50
                const rootY = n.y ?? chambers[0]?.y ?? 0
                const rootZ = n.z ?? chambers[0]?.z ?? 50
                return {
                    id: n.id || `nest_${n.id}`,
                    colonyId: n.id,
                    name: `Nid ${n.id}`,
                    x: rootX,
                    y: rootY,
                    z: rootZ,
                    chambers,
                    tunnels: (n.tunnels || []).map(tu => {
                        const start = chamberMap.get(tu.startChamberId)
                        const end = chamberMap.get(tu.endChamberId)
                        return {
                            from: start ? [start.x, start.y, start.z] : [rootX, rootY, rootZ],
                            to: end ? [end.x, end.y, end.z] : [rootX, rootY - 1.2, rootZ]
                        }
                    })
                }
            })
        }

        // Parse colonies if provided
        let updatedColonies = state.colonies
        if (update.colonies && Array.isArray(update.colonies)) {
            updatedColonies = update.colonies
        }

        // Parse predators from server
        let updatedPredators = state.predators
        if (update.predators && Array.isArray(update.predators)) {
            updatedPredators = update.predators.map(p => ({
                id: p.id || `pred_${Math.random()}`,
                type: p.type || 'SPIDER',
                x: p.x ?? p.posX ?? 50,
                y: p.y ?? p.posY ?? 0.3,
                z: p.z ?? p.posZ ?? 50,
                state: p.state || 'HUNTING',
                health: p.health ?? 100
            }))
        }

        // Tracked Ant telemetry update
        let updatedTrackedAntData = state.trackedAntData
        if (state.trackedAntId) {
            const currentTracked = updatedAnts.find(a => a.id === state.trackedAntId)
            if (currentTracked) {
                const dt = state.stepSeconds || 0.05
                const deltaMeters = ((currentTracked.speedMms || 20.0) * dt) / 1000.0
                updatedTrackedAntData = {
                    ...currentTracked,
                    distanceTraveled: (state.trackedAntData?.distanceTraveled || 0) + deltaMeters,
                    healthHistory: [...(state.trackedAntData?.healthHistory || []), currentTracked.health].slice(-100),
                    energyHistory: [...(state.trackedAntData?.energyHistory || []), currentTracked.energy].slice(-100)
                }
            }
        }

        // Append telemetry snapshot to statsHistory (single-pass O(N), only on recorded ticks)
        let updatedHistory = state.statsHistory
        if (newTick % 3 === 0 || updatedHistory.length === 0) {
            const coloniesPop = {}
            let totalFood = 0, totalWater = 0, totalProtein = 0
            for (let i = 0; i < updatedColonies.length; i++) {
                const c = updatedColonies[i]
                coloniesPop[c.id] = 0
                totalFood += (c.food || 0)
                totalWater += (c.water || 0)
                totalProtein += (c.protein || 0)
            }
            let queens = 0, workers = 0, soldiers = 0, males = 0
            let foraging = 0, digging = 0, nursing = 0, guarding = 0, resting = 0
            for (let i = 0; i < updatedAnts.length; i++) {
                const a = updatedAnts[i]
                if (a.colonyId !== undefined && coloniesPop[a.colonyId] !== undefined) {
                    coloniesPop[a.colonyId]++
                }
                if (a.caste === 'QUEEN') queens++
                else if (a.caste === 'WORKER') workers++
                else if (a.caste === 'SOLDIER') soldiers++
                else if (a.caste === 'MALE') males++
                if (a.job === 'FORAGER') foraging++
                else if (a.job === 'BUILDER') digging++
                else if (a.job === 'NURSE') nursing++
                else if (a.job === 'GUARD') guarding++
                else if (a.job === 'RESTING') resting++
            }
            const statsSnapshot = {
                tick: newTick,
                simTimeSeconds: newSimTime,
                totalPopulation: updatedAnts.length,
                coloniesPop,
                casteBreakdown: { queens, workers, soldiers, males },
                resources: {
                    food: totalFood,
                    water: totalWater,
                    protein: totalProtein,
                    births: Math.floor(newTick / 300),
                    deaths: Math.floor(newTick / 600)
                },
                weather: {
                    temp: updatedEnv.temperature,
                    rain: updatedEnv.weatherState === 'TEMPEST' ? 25.0 : 0.0,
                    phero: (update.pheromones || state.pheromones || []).length
                },
                behaviors: { foraging, digging, nursing, guarding, royalCare: queens, resting },
                performance: {
                    tps: update.tps ?? state.measuredTps ?? 20,
                    targetTps: 20
                }
            }
            updatedHistory = [...state.statsHistory, statsSnapshot].slice(-7200)
        }

        useSimulationStore.setState({
            ticks: newTick,
            highestRecordedTick: Math.max(state.highestRecordedTick, newTick),
            simTimeSeconds: newSimTime,
            simTimeFormatted: calendarTime,
            simRelativeTimeFormatted: relativeTime,
            ants: updatedAnts,
            foodSources: updatedFoodSources,
            predators: updatedPredators,
            environment: updatedEnv,
            nests: updatedNests,
            colonies: updatedColonies,
            statsHistory: updatedHistory,
            trackedAntData: updatedTrackedAntData,
            measuredTps: update.tps ?? state.measuredTps
        })
    })

    networkClient.onScenarioData((scenario) => {
        if (scenario) {
            useSimulationStore.getState().addEventLog({
                severity: 'INFO',
                type: 'SYSTEM',
                source: 'SwarmForge Server',
                message: `Scénario "${scenario.title || scenario.id}" prêt pour export.`
            })
            try {
                const blob = new Blob([JSON.stringify(scenario, null, 2)], { type: 'application/json' })
                const url = URL.createObjectURL(blob)
                const a = document.createElement('a')
                a.href = url
                a.download = `swarmforge_scenario_${scenario.id || Date.now()}.json`
                a.click()
                URL.revokeObjectURL(url)
            } catch (e) {
                console.warn('Could not auto-download scenario blob:', e)
            }
        }
    })
}
