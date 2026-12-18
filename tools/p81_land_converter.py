import struct

def encode(data):
    polygons=[]
    for item in data['features']:
        g=item['geometry']
        if g['type']=='Polygon': polygons.append(g['coordinates'])
        elif g['type']=='MultiPolygon': polygons.extend(g['coordinates'])
        else: raise ValueError(g['type'])
    out=bytearray(b'NEL1')
    def count(n):
        if not 0<n<=1000000: raise ValueError(n)
        out.extend(struct.pack('>I',n))
    count(len(polygons))
    for poly in polygons:
        count(len(poly))
        for ring in poly:
            if len(ring)<4 or ring[0]!=ring[-1]: raise ValueError('Invalid ring')
            count(len(ring))
            for lon,lat in ring:
                if not (-180.00001<=lon<=180.00001 and -90.00001<=lat<=90.00001): raise ValueError('Invalid coordinates')
                out.extend(struct.pack('>ff',max(-180,min(180,lon)),max(-90,min(90,lat))))
    return bytes(out)
