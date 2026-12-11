#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Todas las pruebas, en paralelo: las de Kotlin en la JVM (las de la app y
# las del tratamiento de imágenes, con OpenCV de escritorio; en cada módulo,
# un proceso por procesador, las clases repartidas entre ellos) y las de las
# herramientas en Python (tests/test_*.py), a la vez.
set -euo pipefail
cd "$(dirname "$0")/.."

jvm() {
    # Gradle runs the two modules at once (org.gradle.parallel)
    ./gradlew --quiet :app:testDebugUnitTest :imageprocessing:test
}

python_tools() {
    python3 -B -m unittest discover -s tests -p 'test_*.py'
}

mkdir -p build
jvm > build/jvm-tests.log 2>&1 & j=$!
python_tools > build/python-tests.log 2>&1 & p=$!
status=0
wait $j || { echo "JVM tests FAILED:"; cat build/jvm-tests.log; status=1; }
wait $p || { echo "Python tests FAILED:"; cat build/python-tests.log; status=1; }
if [ $status -eq 0 ]; then
    # Los resultados de cada módulo, sumados
    count() { grep -ho 'tests="[0-9]*"' "$@" | grep -o '[0-9]*' | paste -sd+ | bc; }
    app=$(count app/build/test-results/testDebugUnitTest/*.xml)
    images=$(count imageprocessing/build/test-results/test/*.xml)
    echo "JVM: $((app + images)) tests passed ($app of the app, $images of the image processing)"
    echo "Python: $(grep -oE '^Ran [0-9]+ tests?' build/python-tests.log | grep -oE '[0-9]+') tests passed"
fi
exit $status
