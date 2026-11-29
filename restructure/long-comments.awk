function e() { if (t > 3) print FILENAME ":" s " (" t ")"; r = 0; t = 0 }
FNR == 1 { e() }
/^[ \t]*(\/\/|\/\*|\*)/ { if (!r) s = FNR; r++; if ($0 ~ /^[ \t]*(\/\/+|\/\*+|\*+\/?)[ \t]*[^ \t*\/]/) t++; next }
{ e() }
END { e() }
