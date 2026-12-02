#!/usr/bin/env node
'use strict'

const UTILITY_NAME = '[a-z0-9_*-]+'

const utilityPattern = (flags) => new RegExp(`^@utility\\s+(${UTILITY_NAME})`, flags)

const utilityPositions = (css) => [...css.matchAll(utilityPattern('gm'))]

const declaredUtilities = (css) => utilityPositions(css).map((match) => match[1])

const utilityFamily = (utilityName) => utilityName.replace(/-\*$/, '')

const functionalUtilityFamilies = (css) =>
  declaredUtilities(css)
    .filter((name) => name.endsWith('-*'))
    .map((name) => name.slice(0, -2))

module.exports = {
  UTILITY_NAME,
  utilityPositions,
  declaredUtilities,
  utilityFamily,
  functionalUtilityFamilies,
}
