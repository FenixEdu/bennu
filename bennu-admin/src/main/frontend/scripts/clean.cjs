#!/usr/bin/env node

const fs = require('fs')
const path = require('path')

function clean () {
  const directories = process.argv.slice(2)

  if (directories.length === 0) {
    console.error('Usage: node clean.js <directory1> [directory2] ...')
    console.error('Example: node clean.js dist node_modules')
    process.exit(1)
  }

  for (const dir of directories) {
    const targetPath = path.resolve(dir)

    try {
      fs.accessSync(targetPath)
      console.log(`Cleaning ${targetPath}...`)

      fs.rmSync(targetPath, { 
        recursive: true, 
        force: true 
      })

      console.log(`✓ Cleaned ${targetPath}`)
    } catch (error) {
      if (error.code === 'ENOENT') {
        console.log(`Directory ${targetPath} does not exist, skipping...`)
      } else {
        console.error(`Error cleaning ${targetPath}:`, error.message)
        process.exit(1)
      }
    }
  }
}

clean()
