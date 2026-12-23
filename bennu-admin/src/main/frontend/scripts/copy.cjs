#!/usr/bin/env node

const fs = require('fs')
const path = require('path')

function copyRecursive (src, dest) {
  const srcStat = fs.statSync(src)

  if (srcStat.isDirectory()) {
    fs.mkdirSync(dest, { recursive: true })

    const files = fs.readdirSync(src)
    for (const file of files) {
      const srcFile = path.join(src, file)
      const destFile = path.join(dest, file)
      copyRecursive(srcFile, destFile)
    }
  } else {
    fs.copyFileSync(src, dest)
  }
}

function copy () {
  const args = process.argv.slice(2)

  if (args.length !== 2) {
    console.error('Usage: node copy.js <source-directory> <destination-directory>')
    console.error('Example: node copy.js dist ../build')
    process.exit(1)
  }

  const srcDir = path.resolve(args[0])
  const destDir = path.resolve(args[1])

  try {
    if (!fs.existsSync(srcDir)) {
      console.error(`Source directory ${srcDir} does not exist. Please run build first.`)
      process.exit(1);
    }

    console.log(`Copying ${srcDir} to ${destDir}...`)

    // ensure parent directory exists
    fs.mkdirSync(path.dirname(destDir), { recursive: true })

    copyRecursive(srcDir, destDir)

    console.log(`✓ Successfully copied ${srcDir} to ${destDir}`)
  } catch (error) {
    console.error('Copy operation failed:', error.message)
    process.exit(1);
  }
}

copy()
