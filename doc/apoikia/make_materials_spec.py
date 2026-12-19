#!/usr/bin/env python3
"""Writes the materials block of data/rules/apoikia/specification.xml.

Bricks (the 'hammers' goods) are the basic building material, made of
clay; timber, tools and stone raise the better buildings; smithing
burns timber, and wine and oil are carried in pottery.  Run from the
repository root; it rewrites the part between the two marker comments.
"""
import re

SPEC = 'data/rules/apoikia/specification.xml'
B, T, W, S, TL = 'hammers', 'lumber', 'cloth', 'silver', 'tools'
CLAY, ORE, POT = 'furs', 'ore', 'coats'

# building: (required goods, [production alternatives: (inputs, outputs)])
BUILDINGS = {
    'carpenterHouse': ([], [({CLAY: 3}, {B: 3})]),
    'lumberMill': ([(B, 64), (T, 20), (TL, 10)], [({CLAY: 6}, {B: 6})]),
    'blacksmithHouse': ([(B, 30)], [({ORE: 3, T: 1}, {TL: 3})]),
    'blacksmithShop': ([(B, 64), (T, 20), (TL, 20)],
                       [({ORE: 6, T: 2}, {TL: 6})]),
    'ironWorks': ([(B, 160), (T, 40), (TL, 100)],
                  [({ORE: 6, T: 2}, {TL: 9})]),
    'tobacconistHouse': ([(B, 30)], [({'tobacco': 3, POT: 1}, {'cigars': 3})]),
    'tobacconistShop': ([(B, 64), (T, 20), (TL, 20)],
                        [({'tobacco': 6, POT: 2}, {'cigars': 6})]),
    'cigarFactory': ([(B, 160), (T, 40), (TL, 100)],
                     [({'tobacco': 6, POT: 2}, {'cigars': 9})]),
    'weaverHouse': ([(B, 30)], None),
    'weaverShop': ([(B, 64), (T, 20), (TL, 20)], None),
    'textileMill': ([(B, 160), (T, 40), (TL, 100)], None),
    'distillerHouse': ([(B, 30)], [({'sugar': 3, POT: 1}, {'rum': 3})]),
    'rumDistillery': ([(B, 64), (T, 20), (TL, 20)],
                      [({'sugar': 6, POT: 2}, {'rum': 6})]),
    'rumFactory': ([(B, 160), (T, 40), (TL, 100)],
                   [({'sugar': 6, POT: 2}, {'rum': 9})]),
    'furTraderHouse': ([(B, 30)], None),
    'furTradingPost': ([(B, 56), (T, 20), (TL, 20)], None),
    'furFactory': ([(B, 160), (T, 40), (TL, 100)], None),
    'schoolhouse': ([(B, 64), (T, 20)], None),
    'college': ([(B, 160), (T, 40), (TL, 50)], None),
    'university': ([(B, 200), (S, 60), (TL, 100)], None),
    'armory': ([(B, 52), (T, 20)], [({TL: 3, T: 1}, {'muskets': 3})]),
    'magazine': ([(B, 120), (T, 40), (TL, 50)],
                 [({TL: 6, T: 2}, {'muskets': 6})]),
    'arsenal': ([(B, 240), (T, 40), (TL, 100)],
                [({TL: 9, T: 3}, {'muskets': 9})]),
    'chapel': ([(B, 40), (T, 10)], None),
    'church': ([(B, 30), (S, 40), (T, 20)], None),
    'cathedral': ([(B, 60), (S, 120), (TL, 50)], None),
    'stockade': ([(T, 64)], None),
    'fort': ([(B, 60), (S, 60), (TL, 50)], None),
    'fortress': ([(B, 120), (S, 200), (TL, 100)], None),
    'depot': ([(B, 40), (T, 20)], None),
    'warehouse': ([(B, 60), (T, 30)], None),
    'warehouseExpansion': ([(B, 60), (T, 40), (TL, 20)], None),
    'stables': ([(T, 64)], None),
    'docks': ([(T, 52)], None),
    'drydock': ([(T, 80), (TL, 50)], None),
    'shipyard': ([(T, 160), (B, 60), (TL, 100)], None),
    'printingPress': ([(T, 40), (TL, 20)], None),
    'newspaper': ([(S, 60), (TL, 50)], None),
    'customHouse': ([(B, 100), (S, 60), (TL, 50)], None),
}

UNITS = {
    'caravel': [(T, 100), (W, 30), (TL, 40)],
    'merchantman': [(T, 150), (W, 50), (TL, 80)],
    'galleon': [(T, 250), (W, 80), (TL, 100)],
    'frigate': [(T, 400), (W, 100), (TL, 200)],
    'privateer': [(T, 200), (W, 60), (TL, 120)],
    'manOWar': [(T, 800), (W, 200), (TL, 300)],
    'artillery': [(T, 150), (TL, 40)],
    'wagonTrain': [(T, 40)],
}


def goods(g):
    return 'model.goods.' + g


def required(reqs):
    out = ['      <required-goods delete="true"/>']
    for g, n in reqs:
        out.append('      <required-goods id="%s" value="%d"/>' % (goods(g), n))
    return out


def block():
    out = []
    out.append('  <building-types>')
    out.append('    <!-- Written by doc/apoikia/make_materials_spec.py -->')
    for name, (reqs, prods) in BUILDINGS.items():
        out.append('    <building-type id="model.building.%s" preserve="true">'
                   % name)
        if reqs or name != 'carpenterHouse':
            out += required(reqs)
        if prods:
            out.append('      <production delete="true"/>')
            for ins, outs in prods:
                out.append('      <production>')
                for g, n in ins.items():
                    out.append('        <input goods-type="%s" value="%d"/>'
                               % (goods(g), n))
                for g, n in outs.items():
                    out.append('        <output goods-type="%s" value="%d"/>'
                               % (goods(g), n))
                out.append('      </production>')
        out.append('    </building-type>')
    out.append('  </building-types>')
    return out


def units():
    out = ['  <!-- Ships and carts: timber, sailcloth and tools -->']
    return out


GOODS_XML = """  <goods-types>
    <!-- Bricks, the basic building material, are fired from clay -->
    <goods-type id="model.goods.hammers" is-farmed="false"
                made-from="model.goods.furs"
                ignore-limit="true" storable="false" price="20"/>
    <!-- Stone, from the quarries of hill and mountain -->
    <goods-type id="model.goods.silver" is-farmed="true"
                production-weight="3.0">
      <market initial-amount="1500" initial-price="3" price-difference="2" />
    </goods-type>
  </goods-types>

  <tile-types>
    <!-- Clay pits on the low ground, quarries on the high -->
    <tile-type id="model.tile.plains" preserve="true">
      <production><output goods-type="model.goods.furs" value="2"/></production>
    </tile-type>
    <tile-type id="model.tile.grassland" preserve="true">
      <production><output goods-type="model.goods.furs" value="3"/></production>
    </tile-type>
    <tile-type id="model.tile.prairie" preserve="true">
      <production><output goods-type="model.goods.furs" value="2"/></production>
    </tile-type>
    <tile-type id="model.tile.savannah" preserve="true">
      <production><output goods-type="model.goods.furs" value="2"/></production>
    </tile-type>
    <tile-type id="model.tile.marsh" preserve="true">
      <production><output goods-type="model.goods.furs" value="4"/></production>
    </tile-type>
    <tile-type id="model.tile.swamp" preserve="true">
      <production><output goods-type="model.goods.furs" value="3"/></production>
    </tile-type>
    <tile-type id="model.tile.hills" preserve="true">
      <production><output goods-type="model.goods.silver" value="3"/></production>
    </tile-type>
    <tile-type id="model.tile.mountains" preserve="true">
      <production><output goods-type="model.goods.silver" value="4"/></production>
    </tile-type>
  </tile-types>

"""


def main():
    text = open(SPEC).read()
    text = re.sub(r'  <goods-types>.*?</tile-types>\n\n', lambda m: '',
                  text, count=1, flags=re.S)
    text = text.replace('  <building-types>', GOODS_XML + '  <building-types>', 1)
    new = '\n'.join(block()) + '\n'
    text = re.sub(r'  <building-types>.*?</building-types>\n', lambda m: new,
                  text, count=1, flags=re.S)
    unit_block = ['    <!-- Ships and carts need timber, sailcloth and tools -->']
    for name, reqs in UNITS.items():
        unit_block.append('    <unit-type id="model.unit.%s" preserve="true">'
                          % name)
        unit_block += required(reqs)
        unit_block.append('    </unit-type>')
    unit_xml = '\n'.join(unit_block) + '\n'
    text = re.sub(r'    <!-- Ships and carts.*?(?=  </unit-types>)',
                  lambda m: '', text, count=1, flags=re.S)
    text = text.replace('  </unit-types>', unit_xml + '  </unit-types>', 1)
    open(SPEC, 'w').write(text)


if __name__ == '__main__':
    main()
